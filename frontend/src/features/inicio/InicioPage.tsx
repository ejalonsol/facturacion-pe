import { Link } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { nombreRol } from '../../lib/types'
import { Aviso, Etiqueta } from '../../components/ui'
import { ResumenDelDia } from './ResumenDelDia'

const FASES = [
  { n: 'Base', d: 'Usuarios, empresas y roles', hecho: true },
  { n: 'Corrección técnica e instalación', d: 'Arquitectura verificada y aplicación local en la PC', hecho: true },
  { n: 'Maestros', d: 'Clientes, proveedores, productos, almacenes y series', hecho: true },
  { n: 'Compras e inventario', d: 'Fijan el precio de venta; kardex valorizado a costo promedio', hecho: true },
  { n: 'Ventas', d: 'Facturas, boletas, notas, PDF y envío por email', hecho: true },
  { n: 'Cobros, pagos e informes', d: 'Cuentas por cobrar y pagar, registros de ventas y compras', hecho: true },
  { n: 'Facturación electrónica', d: 'Envío a SUNAT vía OSE/PSE' },
]

export function InicioPage() {
  const { usuario, empresa, empresas } = useAuth()
  const hechas = FASES.filter((f) => f.hecho).length

  return (
    <div>
      <div className="border-b border-borde pb-6">
        <h1 className="text-3xl font-semibold tracking-tight">Hola, {usuario?.nombre.split(' ')[0]}</h1>
        {empresa && (
          <p className="mt-1 text-tenue">
            Trabajando en <span className="font-medium text-texto">{empresa.razonSocial}</span>
            <span className="tabular-nums"> · RUC {empresa.ruc}</span> · {nombreRol(empresa.rol)}
          </p>
        )}
      </div>

      {empresas.length === 0 && (
        <div className="mt-6 max-w-2xl">
          {usuario?.superadmin ? (
            <Aviso tipo="info">
              Aún no hay empresas. <Link to="/empresas" className="font-semibold underline">Crea la primera</Link> para empezar.
            </Aviso>
          ) : (
            <Aviso tipo="info">No tienes empresas asignadas. Pide a un administrador que te dé acceso.</Aviso>
          )}
        </div>
      )}

      {empresa && <ResumenDelDia />}

      <section className="mt-8">
        <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
          <h2 className="text-lg font-semibold">Avance del sistema</h2>
          <span className="text-sm tabular-nums text-tenue">{hechas} de {FASES.length} fases</span>
        </div>
        <div className="mb-5 h-1.5 overflow-hidden rounded-full bg-panel-2" role="progressbar"
          aria-valuenow={hechas} aria-valuemin={0} aria-valuemax={FASES.length} aria-label="Fases completadas">
          <div className="h-full rounded-full bg-marca" style={{ width: `${(hechas / FASES.length) * 100}%` }} />
        </div>
        <ol className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {FASES.map((f, i) => (
            <li key={f.n} className={`tarjeta p-5 ${f.hecho ? 'border-marca/40' : ''}`}>
              <div className="flex items-center justify-between gap-2">
                <span className="text-sm tabular-nums text-tenue">Fase {i + 1}</span>
                {f.hecho ? <Etiqueta color="verde">Disponible</Etiqueta> : <Etiqueta>Próximamente</Etiqueta>}
              </div>
              <p className="mt-3 text-lg font-semibold">{f.n}</p>
              <p className="mt-1 text-sm text-tenue">{f.d}</p>
            </li>
          ))}
        </ol>
      </section>
    </div>
  )
}
