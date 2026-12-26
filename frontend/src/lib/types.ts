export type Rol = 'ADMIN' | 'VENDEDOR' | 'ALMACEN' | 'CONTADOR'

export const ROLES: { valor: Rol; nombre: string; descripcion: string }[] = [
  { valor: 'ADMIN', nombre: 'Administrador', descripcion: 'Todo, incluida la gestión de usuarios' },
  { valor: 'VENDEDOR', nombre: 'Vendedor', descripcion: 'Ventas, cotizaciones y clientes' },
  { valor: 'ALMACEN', nombre: 'Almacén', descripcion: 'Compras, inventario y productos' },
  { valor: 'CONTADOR', nombre: 'Contador', descripcion: 'Comprobantes, cobros, pagos e informes' },
]

export const nombreRol = (r: Rol) => ROLES.find((x) => x.valor === r)?.nombre ?? r

export interface UsuarioSesion {
  id: number
  nombre: string
  email: string
  superadmin: boolean
  debeCambiarClave: boolean
}

export interface EmpresaAcceso {
  id: number
  ruc: string
  razonSocial: string
  nombreComercial: string | null
  rol: Rol
}

export interface Sesion {
  accessToken: string | null
  expiraEnSegundos: number
  usuario: UsuarioSesion
  empresas: EmpresaAcceso[]
}

export interface Pagina<T> {
  content: T[]
  totalElements: number
  page: number
  size: number
  totalPages: number
}

export interface Empresa {
  id: number
  ruc: string
  razonSocial: string
  nombreComercial: string | null
  direccion: string | null
  ubigeo: string | null
  email: string | null
  telefono: string | null
  activo: boolean
  creadoEn: string
  version: number
}

export interface Acceso {
  empresaId: number
  ruc?: string
  razonSocial?: string
  rol: Rol
}

export interface Usuario {
  id: number
  nombre: string
  email: string
  superadmin: boolean
  activo: boolean
  debeCambiarClave: boolean
  ultimoAcceso: string | null
  accesos: Acceso[]
  version: number
}
