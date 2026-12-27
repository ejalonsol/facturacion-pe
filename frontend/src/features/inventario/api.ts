import { api } from '../../lib/api'
import type {
  DocumentoInventario, EstadoPeriodos, Kardex, MovimientoFila, OperacionAjuste, Pagina, Sentido, StockFila, Valorizacion,
} from '../../lib/types'

export interface FiltroStock {
  almacenId?: number | null
  bajoMinimo?: boolean
  conSaldo?: boolean
}

export interface FiltroMovimientos {
  almacenId?: number | null
  productoId?: number | null
  desde?: string
  hasta?: string
}

export interface LineaDocumentoEntrada {
  productoId: number
  cantidad: number
  costoUnitario?: number
}

export interface AjusteEntrada {
  fecha: string
  almacenId: number
  operacion: string
  sentido: Sentido
  observacion?: string
  lineas: LineaDocumentoEntrada[]
}

export interface TransferenciaEntrada {
  fecha: string
  almacenId: number
  almacenDestinoId: number
  observacion?: string
  lineas: LineaDocumentoEntrada[]
}

export const listarStock = (q: string, page: number, f: FiltroStock, size = 20) =>
  api<Pagina<StockFila>>('/inventario/stock', { query: { q, page, size, ...f } })

export const listarMovimientos = (page: number, f: FiltroMovimientos, size = 20) =>
  api<Pagina<MovimientoFila>>('/inventario/movimientos', { query: { page, size, ...f } })

export const consultarKardex = (productoId: number, almacenId: number, desde: string, hasta: string) =>
  api<Kardex>('/inventario/kardex', { query: { productoId, almacenId, desde, hasta } })

/** @param categoria '' = todas; 'ninguna' = productos sin categoría; si no, el id de la categoría. */
export const consultarValorizacion = (fecha: string, almacenId: number | null, categoria = '') =>
  api<Valorizacion>('/inventario/valorizacion', { query: { fecha, almacenId, categoria: categoria || undefined } })

export const operacionesDeAjuste = () => api<OperacionAjuste[]>('/inventario/operaciones-ajuste')

export const listarDocumentos = (page: number, tipo: string | null, size = 20) =>
  api<Pagina<DocumentoInventario>>('/inventario/documentos', { query: { page, size, tipo } })

export const obtenerDocumento = (id: number) => api<DocumentoInventario>(`/inventario/documentos/${id}`)

export const registrarAjuste = (d: AjusteEntrada) =>
  api<DocumentoInventario>('/inventario/ajustes', { method: 'POST', body: d })

export const registrarTransferencia = (d: TransferenciaEntrada) =>
  api<DocumentoInventario>('/inventario/transferencias', { method: 'POST', body: d })

export const anularDocumento = (id: number, motivo: string, version: number) =>
  api<DocumentoInventario>(`/inventario/documentos/${id}/anulacion`, { method: 'POST', body: { motivo, version } })

export const estadoPeriodos = () => api<EstadoPeriodos>('/inventario/periodos')

export const cerrarMes = (mes: string) => api('/inventario/periodos/cierre', { method: 'POST', body: { mes } })

export const reabrirMes = (mes: string) => api('/inventario/periodos/reapertura', { method: 'POST', body: { mes } })
