/*
 * TurnoJusto · CP-12 · carga autenticada desde el navegador.
 *
 * Complementa el plan JMeter (pruebas/jmeter): JMeter mide la SPA, la salud y el rechazo sin token desde
 * GitHub Actions; este script mide los endpoints con sesión, con el token de Entra de una persona que ya
 * inició sesión en https://turnojusto.xkcx.cl. El token no sale del navegador: se lee de la caché de MSAL
 * (sessionStorage) y se entrega a un Web Worker que genera la carga (los workers no sufren el
 * estrangulamiento de temporizadores de las pestañas en segundo plano).
 *
 * Uso: iniciar sesión con un Coordinador o Administrador, abrir la consola (F12), pegar este archivo y
 * ejecutar, por ejemplo:
 *   const r = await TJCarga.mezcla({ usuarios: 50, duracionS: 600, equipoId: 2001, anio: 2026, mes: 12 })
 *   const g = await TJCarga.generacion({ equipoId: 2001, anio: 2027, mes: 2, veces: 3 })
 *
 * Mezcla del plan de pruebas: 70 % Mis turnos, 20 % calendario del equipo y 10 % propuesta del mes.
 * La generación (POST /api/v1/propuestas) se mide aparte y en serie, porque dos generaciones simultáneas
 * del mismo equipo y mes se descartan entre sí por diseño (una sola propuesta vigente).
 */
(() => {
  const config = () => fetch('/config.json', { cache: 'no-store' }).then((r) => r.json())

  function tokenDeLaSesion(scope) {
    const ahora = Math.floor(Date.now() / 1000)
    for (let i = 0; i < sessionStorage.length; i++) {
      const k = sessionStorage.key(i)
      if (!k || !k.toLowerCase().includes('accesstoken')) continue
      try {
        const v = JSON.parse(sessionStorage.getItem(k))
        if (v && v.secret && (v.target || '').toLowerCase().includes(scope.toLowerCase()) && Number(v.expiresOn) > ahora + 120) {
          return v.secret
        }
      } catch { /* entrada que no es JSON */ }
    }
    throw new Error('No hay un token vigente de la API: navega por TurnoJusto (por ejemplo, Mis turnos) y vuelve a intentar.')
  }

  function percentil(ordenados, p) {
    if (!ordenados.length) return 0
    const i = Math.min(ordenados.length - 1, Math.ceil((p / 100) * ordenados.length) - 1)
    return ordenados[Math.max(0, i)]
  }

  function resumir(muestras, segundos) {
    const porNombre = {}
    for (const m of muestras) (porNombre[m.n] ??= []).push(m)
    porNombre.Total = muestras
    const salida = {}
    for (const [n, lista] of Object.entries(porNombre)) {
      const t = lista.map((m) => m.ms).sort((a, b) => a - b)
      const errores = lista.filter((m) => !m.ok).length
      salida[n] = {
        muestras: lista.length,
        errorPct: +(100 * errores / Math.max(1, lista.length)).toFixed(2),
        media: Math.round(t.reduce((a, b) => a + b, 0) / Math.max(1, t.length)),
        p50: Math.round(percentil(t, 50)), p90: Math.round(percentil(t, 90)),
        p95: Math.round(percentil(t, 95)), p99: Math.round(percentil(t, 99)), max: Math.round(t[t.length - 1] ?? 0),
        reqPorSeg: +(lista.length / segundos).toFixed(2),
        codigos: lista.reduce((a, m) => ((a[m.c] = (a[m.c] ?? 0) + 1), a), {}),
      }
    }
    return salida
  }

  // Código del worker: usuarios virtuales con tiempo de lectura de 1 a 3 s entre solicitudes.
  const codigoWorker = `
    onmessage = async (e) => {
      const { api, token, usuarios, duracionS, rampaS, rutas } = e.data
      const fin = performance.now() + duracionS * 1000
      const muestras = []
      const dormir = (ms) => new Promise((r) => setTimeout(r, ms))
      const elegir = () => { const x = Math.random() * 100; let a = 0; for (const r of rutas) { a += r.peso; if (x < a) return r } return rutas[rutas.length - 1] }
      async function usuario(i) {
        await dormir((rampaS * 1000 * i) / usuarios)
        while (performance.now() < fin) {
          const r = elegir()
          const t0 = performance.now()
          let c = 0
          try {
            // Parámetro único y sin caché: Chrome pone en fila las solicitudes GET idénticas (bloqueo de caché) y
            // eso medía la cola del navegador, no el servidor (hallazgo de la primera ejecución, 09-12-2026).
            const sep = r.ruta.includes('?') ? '&' : '?'
            const resp = await fetch(api + r.ruta + sep + '_u=' + i + '-' + Math.random().toString(36).slice(2), { cache: 'no-store', headers: { Authorization: 'Bearer ' + token } })
            c = resp.status
            await resp.arrayBuffer()
          } catch { c = 0 }
          muestras.push({ n: r.nombre, ms: performance.now() - t0, c, ok: r.ok.includes(c) })
          await dormir(1000 + Math.random() * 2000)
        }
      }
      const t0 = Date.now()
      await Promise.all(Array.from({ length: usuarios }, (_, i) => usuario(i)))
      postMessage({ muestras, inicio: new Date(t0).toISOString(), fin: new Date().toISOString() })
    }`

  async function mezcla({ usuarios = 50, duracionS = 600, rampaS = 60, equipoId = 2001, anio = 2026, mes = 12 } = {}) {
    const c = await config()
    const token = tokenDeLaSesion(c.apiScope)
    const q = `equipoId=${equipoId}&anio=${anio}&mes=${mes}`
    const rutas = [
      { nombre: 'Mis turnos', peso: 70, ruta: `/api/v1/calendarios/mis-turnos?anio=${anio}&mes=${mes}`, ok: [200] },
      { nombre: 'Calendario del equipo', peso: 20, ruta: `/api/v1/calendarios?${q}`, ok: [200, 204] },
      { nombre: 'Propuesta del mes', peso: 10, ruta: `/api/v1/propuestas?${q}`, ok: [200, 204] },
    ]
    const w = new Worker(URL.createObjectURL(new Blob([codigoWorker], { type: 'text/javascript' })))
    const r = await new Promise((ok) => { w.onmessage = (e) => ok(e.data); w.postMessage({ api: c.apiUrl.replace(/\/$/, ''), token, usuarios, duracionS, rampaS, rutas }) })
    w.terminate()
    const resultado = { escenario: 'mezcla 70/20/10', usuarios, duracionS, inicio: r.inicio, fin: r.fin, estadisticas: resumir(r.muestras, duracionS) }
    window.__TJCargaResultado = resultado
    return resultado
  }

  async function generacion({ equipoId = 2001, anio, mes, veces = 3 } = {}) {
    const c = await config()
    const api = c.apiUrl.replace(/\/$/, '')
    const h = { Authorization: 'Bearer ' + tokenDeLaSesion(c.apiScope), 'Content-Type': 'application/json' }
    const previa = await fetch(`${api}/api/v1/propuestas?equipoId=${equipoId}&anio=${anio}&mes=${mes}`, { headers: h })
    if (previa.status === 200) throw new Error('Ese mes ya tiene una propuesta vigente: elige un mes sin propuesta para no tocar datos reales.')
    const tiempos = []
    let ultima = null
    let personas = 0
    let filas = 0
    for (let i = 0; i < veces; i++) {
      const t0 = performance.now()
      const r = await fetch(`${api}/api/v1/propuestas`, { method: 'POST', headers: h, body: JSON.stringify({ equipoId, anio, mes }) })
      const ms = performance.now() - t0
      const cuerpo = await r.json().catch(() => ({}))
      tiempos.push({ intento: i + 1, estado: r.status, ms: Math.round(ms), servidorMs: cuerpo.duracionMs ?? null, desviacionMaxima: cuerpo.desviacionMaxima ?? null })
      if (r.ok) {
        ultima = cuerpo.id
        personas = (cuerpo.cuotas ?? []).length
        // Filas que se guardan en Oracle: la propuesta, sus cuotas, sus turnos asignados y sus excepciones (D-16)
        filas = 1 + personas + (cuerpo.detalles ?? []).length + (cuerpo.excepciones ?? []).length
      }
    }
    if (ultima) await fetch(`${api}/api/v1/propuestas/${ultima}/descartar`, { method: 'POST', headers: h })
    const resultado = { escenario: 'generación del mes', equipoId, anio, mes, personas, filas, tiempos, propuestaDescartada: ultima }
    window.__TJGeneracionResultado = resultado
    return resultado
  }

  window.TJCarga = { mezcla, generacion }
  return 'TJCarga listo: TJCarga.mezcla({...}) y TJCarga.generacion({...})'
})()
