const PESOS_RUC = [5, 4, 3, 2, 7, 6, 5, 4, 3, 2]

/** RUC peruano: 11 dígitos, prefijo 10/15/17/20 y dígito verificador módulo 11 (igual que el backend). */
export function rucValido(ruc: string): boolean {
  if (!/^\d{11}$/.test(ruc)) return false
  if (!['10', '15', '17', '20'].includes(ruc.slice(0, 2))) return false
  const suma = PESOS_RUC.reduce((acc, p, i) => acc + p * Number(ruc[i]), 0)
  let digito = 11 - (suma % 11)
  if (digito === 10) digito = 0
  if (digito === 11) digito = 1
  return digito === Number(ruc[10])
}

export const dniValido = (dni: string) => /^\d{8}$/.test(dni)
