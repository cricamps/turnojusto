variable "region" {
  description = "Región de AWS (AWS Academy Learner Lab trabaja en us-east-1)"
  type        = string
  default     = "us-east-1"
}

variable "ambiente" {
  description = "Nombre del ambiente"
  type        = string
  default     = "qa"
}

variable "rol_lab" {
  description = "Rol IAM disponible en AWS Academy para ejecutar tareas de ECS"
  type        = string
  default     = "LabRole"
}

variable "imagen_tag" {
  description = "Etiqueta de las imágenes en ECR (SHA del commit)"
  type        = string
  default     = "latest"
}

variable "desplegar_servicios" {
  description = "Falso en la primera ejecución, antes de que existan imágenes en ECR"
  type        = bool
  default     = true
}

variable "entra_inquilino" {
  description = "Id. del inquilino de Microsoft Entra"
  type        = string
}

variable "entra_secreto" {
  description = "Secreto de cliente de la app TurnoJusto (Microsoft Graph: invitaciones de usuarios)"
  type        = string
  sensitive   = true
}

variable "plataforma_oids" {
  description = "oid de Entra de los operadores de plataforma (alta de empresas). Separados por coma. Vacío = nadie."
  type        = string
  default     = ""
}

variable "entra_emisor" {
  description = "Emisor (iss) de los tokens v2 de Entra: https://login.microsoftonline.com/<tenant-id>/v2.0"
  type        = string
}

variable "entra_audiencia" {
  description = "Audiencia (aud) de los tokens: Client ID de la aplicación TurnoJusto en Entra"
  type        = string
}

variable "db_url" {
  description = "URL JDBC TLS de Oracle Autonomous Database"
  type        = string
  sensitive   = true
}

variable "db_clave_org" {
  description = "Contraseña del usuario ORG_APP"
  type        = string
  sensitive   = true
}

variable "db_clave_emp" {
  description = "Contraseña del usuario EMP_APP"
  type        = string
  sensitive   = true
}

variable "db_clave_tur" {
  description = "Contraseña del usuario TUR_APP (ms-turnos)"
  type        = string
  sensitive   = true
}

variable "db_clave_asg" {
  description = "Contraseña del usuario ASG_APP (ms-asignacion)"
  type        = string
  sensitive   = true
}

variable "url_web_publica" {
  description = "Dominio público de la SPA para revisión (hosting en cPanel), además de CloudFront"
  type        = string
  default     = "https://turnojusto.xkcx.cl"
}

variable "zonas_permitidas" {
  description = "Zonas (AZ ID) donde se ubican el VPC Link, el ALB y las tareas; use1-az3 no soporta VPC Link"
  type        = list(string)
  default     = ["use1-az1", "use1-az2", "use1-az4", "use1-az6"]
}

variable "servicebus_conexion" {
  description = "Conexión de Azure Service Bus (política turnojusto-servicios: Send y Listen). Vacía: los eventos solo quedan en el log"
  type        = string
  default     = ""
  sensitive   = true
}

# ---- Ahorro de créditos del Learner Lab (costos.tf) ----
variable "fargate_spot" {
  description = "Ejecutar los microservicios en Fargate Spot (hasta 70 % más barato; AWS puede reemplazar un contenedor con 2 minutos de aviso)"
  type        = bool
  default     = true
}

variable "apagado_nocturno" {
  description = "Bajar los microservicios a 0 contenedores de noche y subirlos en la mañana (Application Auto Scaling)"
  type        = bool
  default     = true
}

variable "hora_apagado" {
  description = "Hora (0-23) en que QA se apaga"
  type        = number
  default     = 23
}

variable "hora_encendido" {
  description = "Hora (0-23) en que QA se enciende"
  type        = number
  default     = 8
}

variable "zona_horaria" {
  description = "Zona horaria de los horarios de apagado y encendido"
  type        = string
  default     = "America/Santiago"
}

# ---- Reparto entre dos cuentas del Learner Lab (S8) ----
# El docente habilitó dos laboratorios con US$ 50 cada uno y recomendó repartir los componentes entre
# ellos. Cada cuenta ejecuta este mismo módulo con su lista de microservicios; los que no están en la
# cuenta se alcanzan por el API Gateway de la otra (las llamadas usan las rutas /api/v1 y el token del
# usuario). Con los valores por defecto los 5 microservicios corren en una sola cuenta, como antes.
variable "servicios_locales" {
  description = "Microservicios que corren en esta cuenta"
  type        = list(string)
  default     = ["ms-organizacion", "ms-empleados", "ms-turnos", "ms-asignacion", "ms-reportes"]
}

variable "url_api_remota" {
  description = "URL del API Gateway de la otra cuenta (vacía si todo corre en esta)"
  type        = string
  default     = ""
}

variable "es_entrada" {
  description = "Verdadero en la cuenta cuyo API Gateway usa la SPA: también enruta a los microservicios de la otra cuenta"
  type        = bool
  default     = true
}
