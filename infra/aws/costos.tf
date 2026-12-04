# ---- Ahorro de créditos del Learner Lab ----
# QA corre en AWS Academy con un presupuesto fijo (US$ 50). Lo que más consume son los 5 contenedores
# Fargate encendidos las 24 horas, así que:
#   1. Fargate Spot: la misma capacidad, con descuento de hasta 70 %. Si AWS necesita la capacidad
#      avisa con 2 minutos y ECS levanta otro contenedor; para un ambiente de QA es aceptable.
#   2. Apagado nocturno: Application Auto Scaling baja cada servicio a 0 contenedores a las 23:00 y
#      lo vuelve a 1 a las 08:00 (hora de Chile). Funciona dentro de AWS, sin depender de las
#      credenciales temporales del lab que usa GitHub Actions.
# El balanceador interno se mantiene: Cloud Map, la alternativa sin costo fijo, está bloqueado en el lab.

resource "aws_ecs_cluster_capacity_providers" "principal" {
  cluster_name       = aws_ecs_cluster.principal.name
  capacity_providers = var.fargate_spot ? ["FARGATE", "FARGATE_SPOT"] : ["FARGATE"]

  default_capacity_provider_strategy {
    capacity_provider = var.fargate_spot ? "FARGATE_SPOT" : "FARGATE"
    weight            = 1
  }
}

locals {
  servicios_programados = var.apagado_nocturno && var.desplegar_servicios ? local.servicios : {}
}

resource "aws_appautoscaling_target" "servicio" {
  for_each           = local.servicios_programados
  service_namespace  = "ecs"
  scalable_dimension = "ecs:service:DesiredCount"
  resource_id        = "service/${aws_ecs_cluster.principal.name}/${aws_ecs_service.servicio[each.key].name}"
  min_capacity       = 0
  max_capacity       = 1

  # Las acciones programadas y el workflow de pausa cambian estos límites durante el día.
  lifecycle {
    ignore_changes = [min_capacity, max_capacity]
  }
}

resource "aws_appautoscaling_scheduled_action" "apagar" {
  for_each           = local.servicios_programados
  name               = "tj-${var.ambiente}-${each.key}-apagar"
  service_namespace  = aws_appautoscaling_target.servicio[each.key].service_namespace
  resource_id        = aws_appautoscaling_target.servicio[each.key].resource_id
  scalable_dimension = aws_appautoscaling_target.servicio[each.key].scalable_dimension
  schedule           = "cron(0 ${var.hora_apagado} * * ? *)"
  timezone           = var.zona_horaria

  scalable_target_action {
    min_capacity = 0
    max_capacity = 0
  }
}

resource "aws_appautoscaling_scheduled_action" "encender" {
  for_each           = local.servicios_programados
  name               = "tj-${var.ambiente}-${each.key}-encender"
  service_namespace  = aws_appautoscaling_target.servicio[each.key].service_namespace
  resource_id        = aws_appautoscaling_target.servicio[each.key].resource_id
  scalable_dimension = aws_appautoscaling_target.servicio[each.key].scalable_dimension
  schedule           = "cron(0 ${var.hora_encendido} * * ? *)"
  timezone           = var.zona_horaria

  scalable_target_action {
    min_capacity = 1
    max_capacity = 1
  }

  # Application Auto Scaling no admite dos cambios simultáneos sobre el mismo objetivo.
  depends_on = [aws_appautoscaling_scheduled_action.apagar]
}
