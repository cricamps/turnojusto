import { InteractionRequiredAuthError } from '@azure/msal-browser'
import { apiRequest, msal } from '../auth/msal'
import { config } from '../config'

/** Error de la API con el mensaje en español (RFC 9457) y los errores por campo. */
export class ErrorApi extends Error {
  readonly estado: number
  readonly campos: Record<string, string>

  constructor(estado: number, mensaje: string, campos: Record<string, string> = {}) {
    super(mensaje)
    this.estado = estado
    this.campos = campos
  }
}

async function token(): Promise<string> {
  const cuenta = msal().getActiveAccount() ?? msal().getAllAccounts()[0]
  if (!cuenta) throw new ErrorApi(401, 'Tu sesión expiró. Vuelve a iniciar sesión.')
  try {
    const r = await msal().acquireTokenSilent({ ...apiRequest(), account: cuenta })
    return r.accessToken
  } catch (e) {
    if (e instanceof InteractionRequiredAuthError) {
      await msal().acquireTokenRedirect({ ...apiRequest(), account: cuenta })
    }
    throw e
  }
}

/** Llama a la API a través de Amazon API Gateway con el token de Microsoft Entra ID. */
export async function api<T>(ruta: string, opciones: { metodo?: string; cuerpo?: unknown } = {}): Promise<T> {
  if (!config.apiUrl) throw new ErrorApi(0, 'La API de TurnoJusto aún no está configurada en este sitio.')
  let respuesta: Response
  try {
    respuesta = await fetch(`${config.apiUrl}${ruta}`, {
    method: opciones.metodo ?? 'GET',
    headers: {
      Authorization: `Bearer ${await token()}`,
      ...(opciones.cuerpo !== undefined ? { 'Content-Type': 'application/json' } : {}),
    },
    body: opciones.cuerpo !== undefined ? JSON.stringify(opciones.cuerpo) : undefined,
    })
  } catch {
    // La API corre en AWS Academy: si el Learner Lab está detenido, no responde.
    throw new ErrorApi(0, 'Los servicios de TurnoJusto no están disponibles en este momento (el ambiente de AWS podría estar detenido). Intenta nuevamente más tarde.')
  }
  if (!respuesta.ok) {
    let detalle = 'Ocurrió un error inesperado. Intenta nuevamente.'
    let campos: Record<string, string> = {}
    try {
      const p = await respuesta.json()
      detalle = p.detail ?? p.message ?? detalle
      campos = p.campos ?? {}
    } catch {
      if (respuesta.status === 401) detalle = 'Tu sesión expiró. Vuelve a iniciar sesión.'
      if (respuesta.status >= 500) detalle = 'El servicio no está disponible en este momento.'
    }
    throw new ErrorApi(respuesta.status, detalle, campos)
  }
  if (respuesta.status === 204) return undefined as T
  return respuesta.json() as Promise<T>
}

/** Descarga un archivo de la API (por ejemplo, el Excel de reportes) con el token del usuario. */
export async function descargar(ruta: string, nombrePorDefecto: string): Promise<void> {
  if (!config.apiUrl) throw new ErrorApi(0, 'La API de TurnoJusto aún no está configurada en este sitio.')
  let respuesta: Response
  try {
    respuesta = await fetch(`${config.apiUrl}${ruta}`, { headers: { Authorization: `Bearer ${await token()}` } })
  } catch {
    throw new ErrorApi(0, 'Los servicios de TurnoJusto no están disponibles en este momento. Intenta nuevamente más tarde.')
  }
  if (!respuesta.ok) {
    let detalle = 'No se pudo descargar el archivo.'
    try {
      detalle = (await respuesta.json()).detail ?? detalle
    } catch { /* sin cuerpo */ }
    throw new ErrorApi(respuesta.status, detalle)
  }
  const disposicion = respuesta.headers.get('Content-Disposition') ?? ''
  const nombre = /filename="?([^";]+)"?/.exec(disposicion)?.[1] ?? nombrePorDefecto
  const url = URL.createObjectURL(await respuesta.blob())
  const enlace = document.createElement('a')
  enlace.href = url
  enlace.download = nombre
  document.body.appendChild(enlace)
  enlace.click()
  enlace.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
