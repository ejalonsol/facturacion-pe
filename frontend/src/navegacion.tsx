import type { ReactNode } from 'react'
import type { Rol } from './lib/types'
import { AlmacenesPage } from './features/almacenes/AlmacenesPage'
import { CategoriasPage } from './features/categorias/CategoriasPage'
import { ComprasPage } from './features/compras/ComprasPage'
import { NuevaCompraPage } from './features/compras/NuevaCompraPage'
import { EmpresasPage } from './features/empresas/EmpresasPage'
import { RegistroPage } from './features/informes/RegistroPage'
import { InicioPage } from './features/inicio/InicioPage'
import { CierrePage } from './features/inventario/CierrePage'
import { KardexPage } from './features/inventario/KardexPage'
import { MovimientosPage } from './features/inventario/MovimientosPage'
import { StockPage } from './features/inventario/StockPage'
import { ValorizacionPage } from './features/inventario/ValorizacionPage'
import { ProductosPage } from './features/productos/ProductosPage'
import { SeriesPage } from './features/series/SeriesPage'
import { AntiguedadPage } from './features/tesoreria/AntiguedadPage'
import { CuentasPage } from './features/tesoreria/CuentasPage'
import { OperacionesPage } from './features/tesoreria/OperacionesPage'
import { TercerosPage } from './features/terceros/TercerosPage'
import { TipoCambioPage } from './features/tipoCambio/TipoCambioPage'
import { UsuariosPage } from './features/usuarios/UsuariosPage'
import { ComprobantesPage } from './features/ventas/ComprobantesPage'
import { CotizacionesPage } from './features/ventas/CotizacionesPage'
import { NotasPage } from './features/ventas/NotasPage'
import { NuevaVentaPage } from './features/ventas/NuevaVentaPage'

/**
 * Única lista de pantallas: de aquí salen el sidebar y las rutas, para que no se desincronicen.
 *
 * `roles`: quién la ve, según la matriz de permisos del plan. Sin `roles`, todos. El superadministrador
 * y el ADMIN de la empresa ven todo. `soloAdmin`: solo ellos.
 * Una opción sin `pagina` aún no existe: se muestra como «Próximamente» con su fase y no navega.
 */
export interface Opcion {
  ruta: string
  texto: string
  roles?: Rol[]
  soloAdmin?: boolean
  pagina?: ReactNode
  fase?: number
}

export interface Grupo {
  id: string
  texto: string
  icono: string
  opciones: Opcion[]
}

const TODOS: Rol[] = ['VENDEDOR', 'ALMACEN', 'CONTADOR']

export const NAVEGACION: Grupo[] = [
  {
    id: 'inicio', texto: 'Inicio', icono: 'inicio',
    opciones: [{ ruta: '/', texto: 'Resumen del día', pagina: <InicioPage /> }],
  },
  {
    id: 'ventas', texto: 'Ventas', icono: 'ventas',
    opciones: [
      { ruta: '/ventas/comprobantes', texto: 'Comprobantes', roles: ['VENDEDOR', 'CONTADOR'], pagina: <ComprobantesPage /> },
      { ruta: '/ventas/nueva', texto: 'Nueva factura o boleta', roles: ['VENDEDOR'], pagina: <NuevaVentaPage /> },
      { ruta: '/ventas/notas', texto: 'Notas de crédito y débito', roles: ['CONTADOR'], pagina: <NotasPage /> },
      { ruta: '/ventas/cotizaciones', texto: 'Cotizaciones', roles: ['VENDEDOR'], pagina: <CotizacionesPage /> },
    ],
  },
  {
    id: 'compras', texto: 'Compras', icono: 'compras',
    opciones: [
      { ruta: '/compras/comprobantes', texto: 'Comprobantes de compra', roles: ['ALMACEN', 'CONTADOR'], pagina: <ComprasPage /> },
      { ruta: '/compras/nueva', texto: 'Nueva compra', roles: ['ALMACEN', 'CONTADOR'], pagina: <NuevaCompraPage /> },
    ],
  },
  {
    id: 'inventario', texto: 'Inventario', icono: 'inventario',
    opciones: [
      { ruta: '/inventario/stock', texto: 'Stock por almacén', roles: TODOS, pagina: <StockPage /> },
      { ruta: '/inventario/movimientos', texto: 'Movimientos', roles: ['ALMACEN', 'CONTADOR'], pagina: <MovimientosPage /> },
      { ruta: '/inventario/kardex', texto: 'Kardex', roles: ['ALMACEN', 'CONTADOR'], pagina: <KardexPage /> },
      { ruta: '/inventario/valorizacion', texto: 'Valorización a una fecha', roles: ['ALMACEN', 'CONTADOR'], pagina: <ValorizacionPage /> },
      { ruta: '/inventario/cierre', texto: 'Cierre de período', roles: ['CONTADOR'], pagina: <CierrePage /> },
    ],
  },
  {
    id: 'maestros', texto: 'Maestros', icono: 'maestros',
    opciones: [
      { ruta: '/clientes', texto: 'Clientes', roles: TODOS, pagina: <TercerosPage tipo="clientes" /> },
      { ruta: '/proveedores', texto: 'Proveedores', roles: TODOS, pagina: <TercerosPage tipo="proveedores" /> },
      { ruta: '/productos', texto: 'Productos', roles: TODOS, pagina: <ProductosPage /> },
      { ruta: '/categorias', texto: 'Categorías', roles: TODOS, pagina: <CategoriasPage /> },
      { ruta: '/almacenes', texto: 'Almacenes', roles: TODOS, pagina: <AlmacenesPage /> },
      { ruta: '/series', texto: 'Series', roles: TODOS, pagina: <SeriesPage /> },
      { ruta: '/tipo-cambio', texto: 'Tipo de cambio', roles: TODOS, pagina: <TipoCambioPage /> },
    ],
  },
  {
    id: 'tesoreria', texto: 'Cobros y pagos', icono: 'tesoreria',
    opciones: [
      { ruta: '/tesoreria/por-cobrar', texto: 'Cuentas por cobrar', roles: ['VENDEDOR', 'CONTADOR'], pagina: <CuentasPage tipo="COBRAR" /> },
      { ruta: '/tesoreria/por-pagar', texto: 'Cuentas por pagar', roles: ['CONTADOR'], pagina: <CuentasPage tipo="PAGAR" /> },
      { ruta: '/tesoreria/cobros', texto: 'Cobros', roles: ['VENDEDOR', 'CONTADOR'], pagina: <OperacionesPage tipo="COBRO" /> },
      { ruta: '/tesoreria/pagos', texto: 'Pagos', roles: ['CONTADOR'], pagina: <OperacionesPage tipo="PAGO" /> },
    ],
  },
  {
    id: 'informes', texto: 'Informes', icono: 'informes',
    opciones: [
      { ruta: '/informes/ventas', texto: 'Registro de Ventas 14.1', roles: ['CONTADOR'], pagina: <RegistroPage registro="ventas" /> },
      { ruta: '/informes/compras', texto: 'Registro de Compras 8.1', roles: ['CONTADOR'], pagina: <RegistroPage registro="compras" /> },
      { ruta: '/informes/antiguedad', texto: 'Antigüedad de saldos', roles: ['CONTADOR'], pagina: <AntiguedadPage /> },
    ],
  },
  {
    id: 'administracion', texto: 'Administración', icono: 'administracion',
    opciones: [
      { ruta: '/empresas', texto: 'Empresa', soloAdmin: true, pagina: <EmpresasPage /> },
      { ruta: '/usuarios', texto: 'Usuarios', soloAdmin: true, pagina: <UsuariosPage /> },
      { ruta: '/facturacion-electronica', texto: 'Facturación electrónica', soloAdmin: true, fase: 7 },
    ],
  },
]

/** Grupos con solo las opciones que el usuario ve; los grupos vacíos desaparecen. */
export function navegacionVisible(esAdmin: boolean, rol: Rol | null): Grupo[] {
  const ve = (o: Opcion) => esAdmin || (!o.soloAdmin && (!o.roles || (rol != null && o.roles.includes(rol))))
  return NAVEGACION
    .map((g) => ({ ...g, opciones: g.opciones.filter(ve) }))
    .filter((g) => g.opciones.length > 0)
}

/** Opciones que ya existen, para el router. */
export const rutasDisponibles = (grupos: Grupo[]) =>
  grupos.flatMap((g) => g.opciones.filter((o) => o.pagina))
