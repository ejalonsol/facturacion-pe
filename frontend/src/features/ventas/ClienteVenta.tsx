import { BuscadorRemoto } from '../../components/BuscadorRemoto'
import { Campo, Input } from '../../components/ui'
import type { ClienteVenta, Tercero } from '../../lib/types'
import { listarTerceros } from '../terceros/api'

export const RUC = '6'

const buscarClientes = (q: string) => listarTerceros('clientes', q, 0, 15).then((p) => p.content.filter((t) => t.activo))

const NOMBRE_DOC: Record<string, string> = { '1': 'DNI', '4': 'CE', '6': 'RUC', '7': 'Pasaporte' }
export const documentoDe = (t: { tipoDocumento: string | null; numeroDocumento?: string | null }) =>
  t.tipoDocumento ? `${NOMBRE_DOC[t.tipoDocumento] ?? 'Doc.'} ${t.numeroDocumento ?? ''}` : ''

/** El cliente de una cotización, como fila del maestro, para precargar el buscador. */
export function clienteComoTercero(c: ClienteVenta): Tercero | null {
  if (c.id == null) return null
  return {
    id: c.id, tipoDocumento: c.tipoDocumento ?? '', numeroDocumento: c.documento ?? '', nombre: c.nombre,
    direccion: c.direccion, email: c.email, telefono: null, activo: true, creadoEn: '', version: 0,
  }
}

/** Cliente del maestro; si se admite «clientes varios», también un nombre suelto. */
export function CampoCliente({ cliente, setCliente, nombreLibre, setNombreLibre, admiteVarios, ayuda, error }: {
  cliente: Tercero | null
  setCliente: (t: Tercero | null) => void
  nombreLibre: string
  setNombreLibre: (s: string) => void
  admiteVarios: boolean
  ayuda?: string
  error?: string
}) {
  return (
    <div className="grid gap-4 sm:grid-cols-2">
      <Campo etiqueta="Cliente" htmlFor="v_cliente" error={error}
        ayuda={ayuda ?? (admiteVarios ? 'Vacío: clientes varios (solo hasta S/ 700)' : 'Una factura exige un cliente con RUC')}>
        <BuscadorRemoto<Tercero> id="v_cliente" clave="clientes" buscar={buscarClientes} valor={cliente} onElegir={setCliente}
          texto={(t) => t.nombre} detalle={(t) => documentoDe(t)} placeholder="Busca por nombre, RUC o DNI" invalido={!!error} />
      </Campo>
      {admiteVarios && !cliente && (
        <Campo etiqueta="Nombre del cliente (opcional)" htmlFor="v_nombre">
          <Input id="v_nombre" maxLength={200} value={nombreLibre} onChange={(e) => setNombreLibre(e.target.value)}
            placeholder="CLIENTES VARIOS" />
        </Campo>
      )}
      {cliente && (
        <div className="self-end pb-2 text-sm text-tenue">
          {documentoDe(cliente)}{cliente.direccion ? ` · ${cliente.direccion}` : ''}
        </div>
      )}
    </div>
  )
}
