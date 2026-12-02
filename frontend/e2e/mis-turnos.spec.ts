import { expect, test } from '@playwright/test'

// CP-11 · Ver Mis turnos en un celular de 360 px de ancho (Android con Chrome, perfil 360 × 800).
test.use({ viewport: { width: 360, height: 800 }, isMobile: true, hasTouch: true, locale: 'es-CL' })

test.beforeEach(async ({ page }) => {
  await page.clock.setFixedTime(new Date('2026-12-10T10:00:00-03:00'))
  await page.goto('/e2e/mis-turnos.html')
})

test('CP-11: los 4 turnos se leen sin desplazamiento horizontal y el próximo está destacado', async ({ page }) => {
  const tarjetas = page.getByTestId('tarjeta-turno')
  await expect(tarjetas).toHaveCount(4)
  for (const t of await tarjetas.all()) {
    await expect(t).toBeVisible()
    const caja = await t.boundingBox()
    expect(caja!.x).toBeGreaterThanOrEqual(0)
    expect(caja!.x + caja!.width).toBeLessThanOrEqual(360)
  }
  const anchoDocumento = await page.evaluate(() => document.documentElement.scrollWidth)
  expect(anchoDocumento).toBeLessThanOrEqual(360)

  const proximo = page.getByTestId('proximo-turno')
  await expect(proximo).toContainText('Tu próximo turno · mañana')
  await expect(proximo).toContainText('VIE 11-12-2026')
  await expect(page.getByTestId('resumen-mes')).toContainText('3 turnos')
  await expect(page.getByText('Turnos anteriores del mes')).toBeVisible()
  await page.screenshot({ path: 'e2e/resultados/cp-11-mis-turnos-360.png', fullPage: true })
})

test('Solo los turnos propios futuros ofrecen «Pedir reemplazo»', async ({ page }) => {
  await expect(page.getByRole('link', { name: 'Pedir reemplazo' })).toHaveCount(1)
  await expect(page.getByText('Lo cubre otra persona')).toBeVisible()
  await expect(page.getByText('Cubro un reemplazo')).toBeVisible()
  const enlace = page.getByRole('link', { name: 'Pedir reemplazo' })
  await expect(enlace).toHaveAttribute('href', '/reemplazos?asignacion=2')
  const caja = await enlace.boundingBox()
  expect(caja!.height).toBeGreaterThanOrEqual(28)
})
