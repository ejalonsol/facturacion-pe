import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { useAuth } from '../../auth/AuthContext'
import { api } from '../../lib/api'
import { nombreRol, type Pagina, type Usuario } from '../../lib/types'
import { TablaPaginada } from '../../components/TablaPaginada'
import { Encabezado, Etiqueta, Modal } from '../../components/ui'
import { UsuarioForm } from './UsuarioForm'

const fechaHora = (s: string | null) =>
  s ? new Date(s).toLocaleString('es-PE', { dateStyle: 'short', timeStyle: 'short' }) : 'Nunca'

export function UsuariosPage() {
  const { usuario: yo, empresa, recargar } = useAuth()
  const qc = useQueryClient()
  const [editando, setEditando] = useState<Usuario | null | 'nuevo'>(null)

  const guardado = async () => {
    setEditando(null)
    await qc.invalidateQueries({ queryKey: ['usuarios'] })
    await recargar()
  }

  return (
    <>
      <Encabezado
        titulo="Usuarios"
        descripcion={yo?.superadmin ? 'Todos los usuarios y sus roles en cada empresa.' : `Personas con acceso a ${empresa?.razonSocial ?? 'tu empresa'}.`}
        accion={<button type="button" className="btn-pri" onClick={() => setEditando('nuevo')}>+ Nuevo usuario</button>}
      />
      <TablaPaginada<Usuario>
        clave="usuarios"
        placeholder="Buscar por nombre o email"
        cargar={(q, page) => api<Pagina<Usuario>>('/usuarios', { query: { q, page, size: 20 } })}
        onFila={(u) => setEditando(u)}
        columnas={[
          { titulo: 'Nombre', celda: (u) => <><p className="font-medium">{u.nombre}</p><p className="text-sm text-tenue">{u.email}</p></> },
          {
            titulo: 'Rol',
            celda: (u) => u.superadmin ? <Etiqueta color="ambar">Superadministrador</Etiqueta> : (
              <div className="flex flex-wrap gap-1">
                {u.accesos.map((a) => (
                  <Etiqueta key={a.empresaId}>{yo?.superadmin ? `${a.razonSocial}: ` : ''}{nombreRol(a.rol)}</Etiqueta>
                ))}
              </div>
            ),
          },
          { titulo: 'Último acceso', celda: (u) => <span className="whitespace-nowrap tabular-nums text-tenue">{fechaHora(u.ultimoAcceso)}</span> },
          { titulo: 'Estado', celda: (u) => u.activo ? <Etiqueta color="verde">Activo</Etiqueta> : <Etiqueta>Inactivo</Etiqueta> },
        ]}
      />
      <Modal
        abierto={editando !== null}
        titulo={editando === 'nuevo' ? 'Nuevo usuario' : 'Editar usuario'}
        onCerrar={() => setEditando(null)}
      >
        <UsuarioForm
          key={editando === 'nuevo' ? 'nuevo' : editando?.id}
          usuario={editando === 'nuevo' ? null : editando}
          onGuardado={guardado}
          onCancelar={() => setEditando(null)}
        />
      </Modal>
    </>
  )
}
