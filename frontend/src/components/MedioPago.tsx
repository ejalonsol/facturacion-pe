import type { Opcion } from '../lib/types'
import { Campo, Input, Select } from './ui'

export const EFECTIVO = '008'

/**
 * Cómo se cobró o pagó (catálogo 59) y su número de operación. Con `pendiente`, la primera opción es «aún no»
 * (valor vacío): el comprobante queda en cuentas por cobrar o por pagar.
 */
export function MedioPago({ id, etiqueta, medios, medio, numero, onMedio, onNumero, pendiente }: {
  id: string
  etiqueta: string
  medios: Opcion[]
  medio: string
  numero: string
  onMedio: (m: string) => void
  onNumero: (n: string) => void
  pendiente?: string
}) {
  return (
    <>
      <Campo etiqueta={etiqueta} htmlFor={id}>
        <Select id={id} value={medio} onChange={(e) => onMedio(e.target.value)}>
          {pendiente && <option value="">{pendiente}</option>}
          {medios.map((m) => <option key={m.codigo} value={m.codigo}>{m.descripcion}</option>)}
        </Select>
      </Campo>
      {medio !== '' && medio !== EFECTIVO && (
        <Campo etiqueta="N.º de operación" htmlFor={`${id}_num`} ayuda="Opcional: transferencia, voucher, Yape…">
          <Input id={`${id}_num`} maxLength={40} value={numero} onChange={(e) => onNumero(e.target.value)} />
        </Campo>
      )}
    </>
  )
}
