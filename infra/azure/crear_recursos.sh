#!/usr/bin/env bash
# TurnoJusto · recursos de Azure del Sprint 3 (avisos por correo, F11).
#
# Crea o actualiza, de forma idempotente:
#   - Service Bus (Standard) con los tópicos eventos-turnos y eventos-empleados, detección de
#     duplicados de 10 min y la suscripción fn-notificaciones (10 entregas y cola de mensajes muertos);
#   - la suscripción ms-turnos (con filtro) para liberar turnos en traslados y desactivaciones;
#   - dos políticas de acceso: turnojusto-servicios (Send y Listen, para ms-turnos y ms-empleados en AWS)
#     y fn-notificaciones-escucha (solo Listen, para la función);
#   - la cuenta de almacenamiento y la Function App fn-notificaciones (Linux, Java 21, plan de consumo);
#   - Azure Communication Services Email con el dominio administrado por Azure.
#
# Uso (Azure Cloud Shell, Bash):
#   curl -sL https://raw.githubusercontent.com/cricamps/turnojusto/main/infra/azure/crear_recursos.sh | \
#     TJ_CORREO_REDIRIGIR_A=buzon@ejemplo.cl bash
#
# Variables opcionales: AMBIENTE (qa), UBICACION (eastus2), TJ_CORREO_REDIRIGIR_A (solo QA: todos los
# correos van a ese buzón con el destinatario original en el asunto).
set -euo pipefail

AMBIENTE="${AMBIENTE:-qa}"
UBICACION="${UBICACION:-eastus2}"
URL_APP="${TJ_URL_APLICACION:-https://turnojusto.xkcx.cl}"
SUFIJO="$(az account show --query id -o tsv | tr -d '-' | cut -c1-6)"
GRUPO="rg-turnojusto-${AMBIENTE}"
BUS="sb-turnojusto-${AMBIENTE}-${SUFIJO}"
ALMACEN="stturnojusto${AMBIENTE}${SUFIJO}"
FUNCION="func-turnojusto-${AMBIENTE}-${SUFIJO}"
CORREO_SVC="ecs-turnojusto-${AMBIENTE}-${SUFIJO}"
ACS="acs-turnojusto-${AMBIENTE}-${SUFIJO}"
SECRETOS="${HOME}/turnojusto_${AMBIENTE}_secretos.txt"

paso() { printf '\n\033[1;34m==> %s\033[0m\n' "$*"; }

paso "Proveedores de recursos"
for p in Microsoft.ServiceBus Microsoft.Storage Microsoft.Web Microsoft.Communication Microsoft.Insights; do
  az provider register --namespace "$p" --wait >/dev/null
done
az extension add --name communication --upgrade --only-show-errors >/dev/null

paso "Grupo de recursos ${GRUPO} (${UBICACION})"
az group create -n "$GRUPO" -l "$UBICACION" --tags proyecto=turnojusto ambiente="$AMBIENTE" -o none

paso "Service Bus ${BUS}"
az servicebus namespace show -g "$GRUPO" -n "$BUS" -o none 2>/dev/null || \
  az servicebus namespace create -g "$GRUPO" -n "$BUS" -l "$UBICACION" --sku Standard --min-tls 1.2 -o none
for t in eventos-turnos eventos-empleados; do
  az servicebus topic show -g "$GRUPO" --namespace-name "$BUS" -n "$t" -o none 2>/dev/null || \
    az servicebus topic create -g "$GRUPO" --namespace-name "$BUS" -n "$t" \
      --enable-duplicate-detection true --duplicate-detection-history-time-window PT10M \
      --default-message-time-to-live P7D --max-size 1024 -o none
  az servicebus topic subscription show -g "$GRUPO" --namespace-name "$BUS" --topic-name "$t" -n fn-notificaciones -o none 2>/dev/null || \
    az servicebus topic subscription create -g "$GRUPO" --namespace-name "$BUS" --topic-name "$t" -n fn-notificaciones \
      --max-delivery-count 10 --enable-dead-lettering-on-message-expiration true --lock-duration PT1M -o none
done
# ms-turnos además escucha eventos-empleados (suscripción ms-turnos) para liberar turnos en traslados y desactivaciones.
az servicebus topic subscription show -g "$GRUPO" --namespace-name "$BUS" --topic-name eventos-empleados -n ms-turnos -o none 2>/dev/null || \
  az servicebus topic subscription create -g "$GRUPO" --namespace-name "$BUS" --topic-name eventos-empleados -n ms-turnos \
    --max-delivery-count 10 --enable-dead-lettering-on-message-expiration true --lock-duration PT1M -o none
az servicebus topic subscription rule delete -g "$GRUPO" --namespace-name "$BUS" --topic-name eventos-empleados \
  --subscription-name ms-turnos -n '$Default' -o none 2>/dev/null || true
az servicebus topic subscription rule show -g "$GRUPO" --namespace-name "$BUS" --topic-name eventos-empleados \
  --subscription-name ms-turnos -n traslados-y-desactivaciones -o none 2>/dev/null || \
  az servicebus topic subscription rule create -g "$GRUPO" --namespace-name "$BUS" --topic-name eventos-empleados \
    --subscription-name ms-turnos -n traslados-y-desactivaciones \
    --filter-sql-expression "tipoEvento IN ('EmpleadoTrasladado','EmpleadoDesactivado')" -o none
az servicebus namespace authorization-rule create -g "$GRUPO" --namespace-name "$BUS" -n turnojusto-servicios --rights Send Listen -o none
az servicebus namespace authorization-rule create -g "$GRUPO" --namespace-name "$BUS" -n fn-notificaciones-escucha --rights Listen -o none

paso "Almacenamiento ${ALMACEN} (estado de la función y registro de eventos procesados)"
az storage account show -g "$GRUPO" -n "$ALMACEN" -o none 2>/dev/null || \
  az storage account create -g "$GRUPO" -n "$ALMACEN" -l "$UBICACION" --sku Standard_LRS --kind StorageV2 \
    --min-tls-version TLS1_2 --allow-blob-public-access false -o none

paso "Function App ${FUNCION} (Linux, Java 21)"
if ! az functionapp show -g "$GRUPO" -n "$FUNCION" -o none 2>/dev/null; then
  az functionapp create -g "$GRUPO" -n "$FUNCION" --storage-account "$ALMACEN" \
    --consumption-plan-location "$UBICACION" --os-type Linux --runtime java --runtime-version 21 \
    --functions-version 4 --disable-app-insights false -o none \
  || az functionapp create -g "$GRUPO" -n "$FUNCION" --storage-account "$ALMACEN" \
    --flexconsumption-location "$UBICACION" --runtime java --runtime-version 21 -o none
fi
az functionapp update -g "$GRUPO" -n "$FUNCION" --set httpsOnly=true -o none
# Permite el perfil de publicación para el despliegue desde GitHub Actions.
az resource update -g "$GRUPO" --namespace Microsoft.Web --resource-type basicPublishingCredentialsPolicies \
  --parent "sites/${FUNCION}" -n scm --set properties.allow=true -o none

paso "Communication Services Email (dominio administrado por Azure)"
az communication email show -g "$GRUPO" -n "$CORREO_SVC" -o none 2>/dev/null || \
  az communication email create -g "$GRUPO" -n "$CORREO_SVC" --location global --data-location UnitedStates -o none
az communication email domain show -g "$GRUPO" --email-service-name "$CORREO_SVC" -n AzureManagedDomain -o none 2>/dev/null || \
  az communication email domain create -g "$GRUPO" --email-service-name "$CORREO_SVC" -n AzureManagedDomain \
    --location global --domain-management AzureManaged -o none
DOMINIO_ID=$(az communication email domain show -g "$GRUPO" --email-service-name "$CORREO_SVC" -n AzureManagedDomain --query id -o tsv)
REMITENTE="DoNotReply@$(az communication email domain show -g "$GRUPO" --email-service-name "$CORREO_SVC" -n AzureManagedDomain --query mailFromSenderDomain -o tsv)"
az communication show -g "$GRUPO" -n "$ACS" -o none 2>/dev/null || \
  az communication create -g "$GRUPO" -n "$ACS" --location global --data-location UnitedStates -o none
az communication update -g "$GRUPO" -n "$ACS" --linked-domains "$DOMINIO_ID" -o none

paso "Configuración de la función (los secretos se leen aquí y no se muestran)"
ESCUCHA=$(az servicebus namespace authorization-rule keys list -g "$GRUPO" --namespace-name "$BUS" -n fn-notificaciones-escucha --query primaryConnectionString -o tsv)
ACS_CONEXION=$(az communication list-key -g "$GRUPO" -n "$ACS" --query primaryConnectionString -o tsv)
az functionapp config appsettings set -g "$GRUPO" -n "$FUNCION" -o none --settings \
  "TJ_SERVICEBUS=${ESCUCHA}" "TJ_ACS_CONEXION=${ACS_CONEXION}" "TJ_CORREO_REMITENTE=${REMITENTE}" \
  "TJ_URL_APLICACION=${URL_APP}" "TJ_CORREO_REDIRIGIR_A=${TJ_CORREO_REDIRIGIR_A:-}"

ENVIO=$(az servicebus namespace authorization-rule keys list -g "$GRUPO" --namespace-name "$BUS" -n turnojusto-servicios --query primaryConnectionString -o tsv)
umask 077
{
  echo "# TurnoJusto ${AMBIENTE} · valores para los secretos de GitHub (no compartir)"
  echo
  echo "## TJ_SERVICEBUS_CONEXION (ms-turnos y ms-empleados: publicar y escuchar)"
  echo "${ENVIO}"
  echo
  echo "## AZURE_FUNCTIONAPP_PUBLISH_PROFILE (despliegue de fn-notificaciones)"
  az functionapp deployment list-publishing-profiles -g "$GRUPO" -n "$FUNCION" --xml
} > "$SECRETOS"

paso "Listo"
cat <<RES
Grupo de recursos : ${GRUPO}
Service Bus       : ${BUS} (tópicos eventos-turnos y eventos-empleados, suscripción fn-notificaciones)
Function App      : ${FUNCION}
Remitente         : ${REMITENTE}
Redirección QA    : ${TJ_CORREO_REDIRIGIR_A:-(sin redirección)}

Los valores para GitHub quedaron en ${SECRETOS} (solo los puede leer tu usuario).
Ábrelo con:  cat ${SECRETOS}
Variable de GitHub AZURE_FUNCTIONAPP_NAME = ${FUNCION}
RES
