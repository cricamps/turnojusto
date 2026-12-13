# ---- Amazon API Gateway (HTTP API): único punto de entrada ----
resource "aws_apigatewayv2_api" "principal" {
  name          = "turnojusto-${var.ambiente}"
  protocol_type = "HTTP"
  description   = "Puerta de entrada de TurnoJusto: valida el JWT de Entra y enruta a cada microservicio"
  cors_configuration {
    allow_origins  = [var.url_web_publica, "http://localhost:5173"]
    allow_methods  = ["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"]
    allow_headers  = ["authorization", "content-type"]
    expose_headers = ["content-disposition"]
    max_age        = 3600
  }
}

resource "aws_apigatewayv2_authorizer" "entra" {
  api_id           = aws_apigatewayv2_api.principal.id
  name             = "entra-id"
  authorizer_type  = "JWT"
  identity_sources = ["$request.header.Authorization"]
  jwt_configuration {
    issuer   = var.entra_emisor
    audience = [var.entra_audiencia]
  }
}

resource "aws_apigatewayv2_vpc_link" "principal" {
  name               = "turnojusto-${var.ambiente}"
  subnet_ids         = data.aws_subnets.publicas.ids
  security_group_ids = [aws_security_group.vpc_link.id]
}

resource "aws_apigatewayv2_integration" "servicio" {
  for_each           = local.servicios
  api_id             = aws_apigatewayv2_api.principal.id
  integration_type   = "HTTP_PROXY"
  integration_method = "ANY"
  integration_uri    = aws_lb_listener.servicio[each.key].arn
  connection_type    = "VPC_LINK"
  connection_id      = aws_apigatewayv2_vpc_link.principal.id
}

# Microservicios de la otra cuenta: se reenvía la solicitud completa (ruta y token) a su API Gateway,
# que vuelve a validar el JWT y la entrega a su ALB interno.
resource "aws_apigatewayv2_integration" "remota" {
  for_each             = toset(local.remotos_enrutados)
  api_id               = aws_apigatewayv2_api.principal.id
  integration_type     = "HTTP_PROXY"
  integration_method   = "ANY"
  integration_uri      = var.url_api_remota
  request_parameters   = { "overwrite:path" = "$request.path" }
  timeout_milliseconds = 30000

  # Al volver a una sola cuenta, las rutas deben apuntar a la integración local antes de borrar esta
  # (API Gateway rechaza borrar una integración que todavía usa alguna ruta).
  lifecycle {
    create_before_destroy = true
  }
}

locals {
  # Ruta → microservicio. Las rutas de negocio exigen token; la salud y los contratos OpenAPI son públicos.
  # Se declaran métodos explícitos (no ANY) para que las solicitudes OPTIONS de CORS no pasen por el
  # autorizador JWT: API Gateway responde el preflight con la configuración CORS de la API.
  recursos = {
    "/api/v1/empresa"              = "ms-organizacion"
    "/api/v1/regiones"             = "ms-organizacion"
    "/api/v1/sucursales"           = "ms-organizacion"
    "/api/v1/sucursales/{proxy+}"  = "ms-organizacion"
    "/api/v1/equipos"              = "ms-organizacion"
    "/api/v1/equipos/{proxy+}"     = "ms-organizacion"
    "/api/v1/feriados"             = "ms-organizacion"
    "/api/v1/feriados/{proxy+}"    = "ms-organizacion"
    "/api/v1/empleados"            = "ms-empleados"
    "/api/v1/empleados/{proxy+}"   = "ms-empleados"
    "/api/v1/turnos/{proxy+}"      = "ms-turnos"
    "/api/v1/calendarios"          = "ms-turnos"
    "/api/v1/calendarios/{proxy+}" = "ms-turnos"
    "/api/v1/propuestas"           = "ms-asignacion"
    "/api/v1/propuestas/{proxy+}"  = "ms-asignacion"
    "/api/v1/reemplazos"           = "ms-turnos"
    "/api/v1/reemplazos/{proxy+}"  = "ms-turnos"
    "/api/v1/reportes/{proxy+}"    = "ms-reportes"
  }
  metodos = ["GET", "POST", "PUT", "PATCH", "DELETE"]
  # Esta cuenta enruta sus microservicios y, si es la entrada de la SPA, también los de la otra cuenta.
  remotos_enrutados = var.es_entrada ? local.remotos : []
  enrutados         = concat(keys(local.servicios), local.remotos_enrutados)
  integracion_id = merge(
    { for k, v in aws_apigatewayv2_integration.servicio : k => v.id },
    { for k, v in aws_apigatewayv2_integration.remota : k => v.id },
  )
  rutas = merge([
    for ruta, servicio in local.recursos : { for m in local.metodos : "${m} ${ruta}" => servicio }
    if contains(local.enrutados, servicio)
  ]...)
  publicas = {
    "GET /organizacion/actuator/health" = { servicio = "ms-organizacion", ruta = "/actuator/health" }
    "GET /empleados/actuator/health"    = { servicio = "ms-empleados", ruta = "/actuator/health" }
    "GET /turnos/actuator/health"       = { servicio = "ms-turnos", ruta = "/actuator/health" }
    "GET /asignacion/actuator/health"   = { servicio = "ms-asignacion", ruta = "/actuator/health" }
    "GET /reportes/actuator/health"     = { servicio = "ms-reportes", ruta = "/actuator/health" }
    "GET /organizacion/v3/api-docs"     = { servicio = "ms-organizacion", ruta = "/v3/api-docs" }
    "GET /empleados/v3/api-docs"        = { servicio = "ms-empleados", ruta = "/v3/api-docs" }
    "GET /turnos/v3/api-docs"           = { servicio = "ms-turnos", ruta = "/v3/api-docs" }
    "GET /asignacion/v3/api-docs"       = { servicio = "ms-asignacion", ruta = "/v3/api-docs" }
    "GET /reportes/v3/api-docs"         = { servicio = "ms-reportes", ruta = "/v3/api-docs" }
  }
}

resource "aws_apigatewayv2_route" "protegida" {
  for_each           = local.rutas
  api_id             = aws_apigatewayv2_api.principal.id
  route_key          = each.key
  target             = "integrations/${local.integracion_id[each.value]}"
  authorization_type = "JWT"
  authorizer_id      = aws_apigatewayv2_authorizer.entra.id
}

locals {
  publicas_locales = { for k, v in local.publicas : k => v if contains(keys(local.servicios), v.servicio) }
  publicas_remotas = { for k, v in local.publicas : k => v if contains(local.remotos_enrutados, v.servicio) }
}

resource "aws_apigatewayv2_integration" "publica" {
  for_each           = local.publicas_locales
  api_id             = aws_apigatewayv2_api.principal.id
  integration_type   = "HTTP_PROXY"
  integration_method = "GET"
  integration_uri    = aws_lb_listener.servicio[each.value.servicio].arn
  connection_type    = "VPC_LINK"
  connection_id      = aws_apigatewayv2_vpc_link.principal.id
  request_parameters = { "overwrite:path" = each.value.ruta }
}

resource "aws_apigatewayv2_route" "publica" {
  for_each  = local.publicas_locales
  api_id    = aws_apigatewayv2_api.principal.id
  route_key = each.key
  target    = "integrations/${aws_apigatewayv2_integration.publica[each.key].id}"
}

# Salud y contratos de los microservicios de la otra cuenta: su API Gateway tiene las mismas rutas públicas.
resource "aws_apigatewayv2_route" "publica_remota" {
  for_each  = local.publicas_remotas
  api_id    = aws_apigatewayv2_api.principal.id
  route_key = each.key
  target    = "integrations/${aws_apigatewayv2_integration.remota[each.value.servicio].id}"
}

resource "aws_apigatewayv2_stage" "default" {
  api_id      = aws_apigatewayv2_api.principal.id
  name        = "$default"
  auto_deploy = true
  # O-7 / D-14 (S8): con 25 solicitudes/s por ruta, la prueba de 50 usuarios (CP-12) recibió 429 en la ruta de
  # calendarios, que concentra Mis turnos y el calendario (90 % del tráfico). Se deja holgura de 4 veces la carga
  # esperada; el límite sigue protegiendo los créditos del Learner Lab ante un cliente descontrolado.
  default_route_settings {
    throttling_burst_limit = 200
    throttling_rate_limit  = 100
  }
}
