import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext'
import type { Empresa } from '../../lib/types'
import { TablaPaginada } from '../../components/TablaPaginada'
import { Aviso, Cargando, Encabezado, Etiqueta, Modal } from '../../components/ui'
import { EmpresaForm } from './EmpresaForm'
import { LogoEmpresa } from './LogoEmpresa'
import { listarEmpresas } from './api'
import { useEmpresa } from './hooks'

export function EmpresasPage() {
  const { usuario } = useAuth()
  return usuario?.superadmin ? <TodasLasEmpresas /> : <MiEmpresa />
}

/** Superadministrador: lista de todas las empresas, alta y edición. */
function TodasLasEmpresas() {
  const { recargar } = useAuth()
  const [editando, setEditando] = useState<Empresa | null | 'nueva'>(null)

  const guardada = async () => {
    setEditando(null)
    await recargar() // actualiza el selector de empresa
  }

  return (
    <>
      <Encabezado
        titulo="Empresas"
        descripcion="Cada empresa tiene sus propios clientes, productos, comprobantes e inventario."
        accion={<button type="button" className="btn-pri" onClick={() => setEditando('nueva')}>+ Nueva empresa</button>}
      />
      <TablaPaginada<Empresa>
        clave="empresas"
        placeholder="Buscar por RUC o razón social"
        cargar={listarEmpresas}
        onFila={(e) => setEditando(e)}
        vacio="Crea tu primera empresa para empezar a facturar."
        columnas={[
          { titulo: 'RUC', celda: (e) => <span className="tabular-nums text-tenue">{e.ruc}</span> },
          {
            titulo: 'Razón social',
            celda: (e) => <><p className="font-medium">{e.razonSocial}</p>{e.nombreComercial && <p className="text-sm text-tenue">{e.nombreComercial}</p>}</>,
          },
          { titulo: 'Estado', celda: (e) => e.activo ? <Etiqueta color="verde">Activa</Etiqueta> : <Etiqueta>Inactiva</Etiqueta> },
        ]}
      />
      <Modal
        abierto={editando !== null}
        titulo={editando === 'nueva' ? 'Nueva empresa' : 'Editar empresa'}
        onCerrar={() => setEditando(null)}
      >
        <EmpresaForm
          key={editando === 'nueva' ? 'nueva' : editando?.id}
          empresa={editando === 'nueva' ? null : editando}
          puedeCambiarRucYEstado
          onGuardada={guardada}
          onCancelar={() => setEditando(null)}
        />
        {editando && editando !== 'nueva' && <LogoDeEmpresa id={editando.id} />}
      </Modal>
    </>
  )
}

/** En la edición del superadministrador: el logo, con la empresa recién leída. */
function LogoDeEmpresa({ id }: { id: number }) {
  const { data } = useEmpresa(id)
  return data ? <div className="mt-6 border-t border-borde pt-6"><LogoEmpresa empresa={data} /></div> : null
}

/** ADMIN de una empresa: edita los datos de la empresa activa. */
function MiEmpresa() {
  const { empresa, recargar } = useAuth()
  const { data, isLoading, error } = useEmpresa(empresa?.id)
  if (!empresa) return <Aviso tipo="info">No tienes ninguna empresa asignada.</Aviso>
  return (
    <div className="max-w-3xl">
      <Encabezado titulo="Mi empresa" descripcion="Datos fiscales que aparecerán en tus comprobantes." />
      {error ? <Aviso>{(error as Error).message}</Aviso>
        : isLoading || !data ? <Cargando />
        : (
          <div className="tarjeta p-6">
            <EmpresaForm
              key={`${data.id}-${data.version}`}
              empresa={data}
              puedeCambiarRucYEstado={false}
              onGuardada={() => recargar()}
            />
          </div>
        )}
      {data && (
        <div className="tarjeta mt-6 p-6">
          <LogoEmpresa empresa={data} />
        </div>
      )}
    </div>
  )
}
