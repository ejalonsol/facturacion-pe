import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useAuth } from '../../auth/AuthContext'
import { api } from '../../lib/api'
import type { Empresa, Pagina } from '../../lib/types'
import { TablaPaginada } from '../../components/TablaPaginada'
import { Aviso, Cargando, Encabezado, Etiqueta, Modal } from '../../components/ui'
import { EmpresaForm } from './EmpresaForm'

export function EmpresasPage() {
  const { usuario } = useAuth()
  return usuario?.superadmin ? <TodasLasEmpresas /> : <MiEmpresa />
}

/** Superadministrador: lista de todas las empresas, alta y edición. */
function TodasLasEmpresas() {
  const qc = useQueryClient()
  const { recargar } = useAuth()
  const [editando, setEditando] = useState<Empresa | null | 'nueva'>(null)

  const guardada = async () => {
    setEditando(null)
    await qc.invalidateQueries({ queryKey: ['empresas'] })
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
        cargar={(q, page) => api<Pagina<Empresa>>('/empresas', { query: { q, page, size: 20 } })}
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
      </Modal>
    </>
  )
}

/** ADMIN de una empresa: edita los datos de la empresa activa. */
function MiEmpresa() {
  const { empresa, recargar } = useAuth()
  const qc = useQueryClient()
  const { data, isLoading, error } = useQuery({
    queryKey: ['empresa', empresa?.id],
    queryFn: () => api<Empresa>(`/empresas/${empresa!.id}`),
    enabled: !!empresa,
  })
  if (!empresa) return <Aviso tipo="info">No tienes ninguna empresa asignada.</Aviso>
  return (
    <div className="max-w-3xl">
      <Encabezado titulo="Mi empresa" descripcion="Datos fiscales que aparecerán en tus comprobantes." />
      {error ? <Aviso>{(error as Error).message}</Aviso>
        : isLoading || !data ? <Cargando />
        : (
          <div className="tarjeta p-6">
            <EmpresaForm
              key={data.id}
              empresa={data}
              puedeCambiarRucYEstado={false}
              onGuardada={async (e) => {
                qc.setQueryData(['empresa', empresa.id], e)
                await recargar()
              }}
            />
          </div>
        )}
    </div>
  )
}
