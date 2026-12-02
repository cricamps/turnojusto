#!/usr/bin/env bash
# TurnoJusto · publica fn-notificaciones en la Function App de QA desde Azure Cloud Shell.
#
# Compila la función desde el repositorio público, arma el paquete y lo sube con el despliegue
# por zip (One Deploy), que es el que admite el plan Flex Consumption. No necesita credenciales
# adicionales: usa la sesión de Azure de Cloud Shell.
#
# Uso:  curl -sL https://raw.githubusercontent.com/cricamps/turnojusto/main/infra/azure/desplegar_funcion.sh | bash
set -euo pipefail

AMBIENTE="${AMBIENTE:-qa}"
REF="${REF:-main}"
SUFIJO="$(az account show --query id -o tsv | tr -d '-' | cut -c1-6)"
GRUPO="rg-turnojusto-${AMBIENTE}"
FUNCION="func-turnojusto-${AMBIENTE}-${SUFIJO}"
TRABAJO="$(mktemp -d)"

echo "==> Código (${REF})"
git clone -q --depth 1 --branch "$REF" https://github.com/cricamps/turnojusto.git "$TRABAJO/repo"
cd "$TRABAJO/repo/services/fn-notificaciones"
git log -1 --format='    commit %h · %s'

echo "==> Compilación"
# Cloud Shell trae Java 17: se compila con release 17, que corre sin cambios en el runtime Java 21 de la función.
JAVA=$(java -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1)
OPC=""; [ "${JAVA:-0}" -lt 21 ] && OPC="-Dmaven.compiler.release=17"
mvn -B -q package -DskipTests -Djacoco.skip=true -Dazure.functions.allow.telemetry=false $OPC
(cd target/azure-functions/turnojusto-qa-notificaciones && zip -qr "$TRABAJO/fn.zip" .)
ls -lh "$TRABAJO/fn.zip" | awk '{print "    paquete " $5}'

echo "==> Publicación en ${FUNCION}"
az functionapp deployment source config-zip -g "$GRUPO" -n "$FUNCION" --src "$TRABAJO/fn.zip" -o none
sleep 20
az functionapp function list -g "$GRUPO" -n "$FUNCION" --query "[].name" -o tsv
echo "Listo: fn-notificaciones publicada."
