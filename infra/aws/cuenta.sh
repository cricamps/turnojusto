#!/usr/bin/env bash
# Despliegue de TurnoJusto en una cuenta del Learner Lab (lo usa .github/workflows/deploy.yml).
#
# Desde la semana 8 QA se reparte entre dos laboratorios de AWS Academy, cada uno con su presupuesto:
#   principal  · API Gateway de entrada de la SPA + ms-organizacion, ms-empleados y ms-turnos
#   secundaria · API Gateway + ms-asignacion y ms-reportes
# Cada cuenta usa un perfil de AWS CLI (~/.aws/credentials) y su propia copia del módulo de Terraform,
# con el estado en un bucket S3 de esa misma cuenta.
#
# Uso:
#   cuenta.sh preparar <perfil>
#   cuenta.sh api_url  <perfil>
#   cuenta.sh imagenes <perfil> <locales_json>
#   cuenta.sh aplicar  <perfil> <locales_json> <url_api_remota> <es_entrada> [opciones de terraform apply]
set -euo pipefail

ORIGEN="$(cd "$(dirname "$0")" && pwd)"
ACCION="$1"
PERFIL="$2"
DIR="/tmp/tf-${PERFIL}"
export AWS_PROFILE="$PERFIL"
export AWS_REGION="${AWS_REGION:-us-east-1}"
AMBIENTE="${TF_VAR_ambiente:-qa}"

cuenta() { aws sts get-caller-identity --query Account --output text; }

case "$ACCION" in
  preparar)
    rm -rf "$DIR" && mkdir -p "$DIR"
    cp "$ORIGEN"/*.tf "$DIR"/
    BUCKET="turnojusto-tfstate-$(cuenta)"
    aws s3api head-bucket --bucket "$BUCKET" 2>/dev/null || aws s3api create-bucket --bucket "$BUCKET" --region "$AWS_REGION" >/dev/null
    aws s3api put-bucket-versioning --bucket "$BUCKET" --versioning-configuration Status=Enabled
    terraform -chdir="$DIR" init -input=false -reconfigure \
      -backend-config="bucket=${BUCKET}" \
      -backend-config="key=${AMBIENTE}/terraform.tfstate" \
      -backend-config="region=${AWS_REGION}" >/dev/null
    echo "Cuenta $(cuenta) lista (perfil ${PERFIL}, estado en s3://${BUCKET})"
    ;;

  api_url)
    aws apigatewayv2 get-apis --query "Items[?Name=='turnojusto-${AMBIENTE}'].ApiEndpoint | [0]" --output text | sed 's/^None$//'
    ;;

  imagenes)
    LOCALES="$3"
    terraform -chdir="$DIR" apply -input=false -auto-approve \
      -var "servicios_locales=${LOCALES}" \
      -target=aws_ecr_repository.servicio -target=aws_ecr_lifecycle_policy.limpieza
    REGISTRO="$(cuenta).dkr.ecr.${AWS_REGION}.amazonaws.com"
    aws ecr get-login-password | docker login --username AWS --password-stdin "$REGISTRO" >/dev/null
    for s in $(echo "$LOCALES" | jq -r '.[]'); do
      docker build -q -t "$REGISTRO/turnojusto/$s:${TF_VAR_imagen_tag}" -t "$REGISTRO/turnojusto/$s:latest" "services/$s"
      docker push -q --all-tags "$REGISTRO/turnojusto/$s"
    done
    ;;

  aplicar)
    LOCALES="$3"
    REMOTA="$4"
    ENTRADA="$5"
    shift 5
    VARS=(-var "servicios_locales=${LOCALES}" -var "url_api_remota=${REMOTA}" -var "es_entrada=${ENTRADA}")
    # Al volver a una sola cuenta, API Gateway no deja borrar una integración hacia la otra cuenta mientras
    # alguna ruta la use, y Terraform intenta borrarla antes de mover las rutas (409, Despliegue QA #23 y #24).
    # Por eso se sacan del estado, se aplica (las rutas pasan a las integraciones locales) y luego se borran
    # con la CLI, cuando ya ninguna ruta las usa.
    HUERFANAS=""
    if [ -z "$REMOTA" ] && [ "$#" -eq 0 ]; then
      HUERFANAS=$(terraform -chdir="$DIR" show -json | jq -r '
        [.values.root_module.resources[]? | select(.type == "aws_apigatewayv2_integration" and .name == "remota")
         | "\(.values.api_id) \(.values.id)"] | join(",")')
      for r in $(terraform -chdir="$DIR" state list | grep '^aws_apigatewayv2_integration\.remota' || true); do
        terraform -chdir="$DIR" state rm "$r"
      done
    fi
    terraform -chdir="$DIR" apply -input=false -auto-approve "${VARS[@]}" "$@"
    echo "$HUERFANAS" | tr ',' '\n' | while read -r API ID; do
      if [ -n "$ID" ]; then
        aws apigatewayv2 delete-integration --api-id "$API" --integration-id "$ID" && echo "Integración remota $ID eliminada"
      fi
    done
    ;;

  *)
    echo "Acción desconocida: $ACCION" >&2
    exit 2
    ;;
esac
