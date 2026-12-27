import { useMemo, useState } from 'react'
import { Aviso, Casilla } from '../../components/ui'
import type { ResultadoImportacion } from '../../lib/types'
import { validarImportacion } from './api'
import { useCatalogosProducto, useImportarProductos } from './hooks'

/** Fila de ejemplo de la plantilla, en el mismo orden que las columnas. */
const EJEMPLO = ['GAL-001', 'Galletas de vainilla 100 g', 'Snacks', 'NIU', '10', 'si', '10']

/**
 * Importación de productos desde CSV en dos pasos: primero se valida (no guarda nada y muestra los errores
 * por fila); después se confirma, y se importa todo o nada.
 */
export function ImportarProductos({ onListo }: { onListo: () => void }) {
  const { data: catalogos } = useCatalogosProducto()
  const importar = useImportarProductos()
  const [archivo, setArchivo] = useState<File | null>(null)
  const [validacion, setValidacion] = useState<ResultadoImportacion | null>(null)
  const [validando, setValidando] = useState(false)
  const [actualizar, setActualizar] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [final, setFinal] = useState<ResultadoImportacion | null>(null)

  const plantilla = useMemo(() => {
    if (!catalogos) return null
    const csv = `${catalogos.columnasCsv.join(';')}\r\n${EJEMPLO.join(';')}\r\n`
    return URL.createObjectURL(new Blob(['\uFEFF', csv], { type: 'text/csv;charset=utf-8' }))
  }, [catalogos])

  const elegir = async (f: File | null) => {
    setArchivo(f)
    setValidacion(null)
    setFinal(null)
    setError(null)
    if (!f) return
    setValidando(true)
    try {
      setValidacion(await validarImportacion(f))
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setValidando(false)
    }
  }

  const confirmar = async () => {
    if (!archivo) return
    setError(null)
    try {
      const r = await importar.mutateAsync({ csv: archivo, actualizar })
      if (r.errores.length) setValidacion(r)
      else setFinal(r)
    } catch (e) {
      setError((e as Error).message)
    }
  }

  if (final) {
    return (
      <div className="space-y-4">
        <Aviso tipo="ok">
          Se importaron {final.importados} productos
          {final.categoriasNuevas.length > 0 && ` y se crearon las categorías ${final.categoriasNuevas.join(', ')}`}.
        </Aviso>
        <div className="flex justify-end border-t border-borde pt-4"><button type="button" className="btn-pri" onClick={onListo}>Listo</button></div>
      </div>
    )
  }

  const v = validacion
  const aImportar = v ? v.nuevos + (actualizar ? v.existentes : 0) : 0

  return (
    <div className="space-y-4">
      <p className="text-sm text-tenue">
        Columnas, separadas por punto y coma o coma: <code className="text-texto">{catalogos?.columnasCsv.join(', ')}</code>.
        La unidad y la afectación van con su código SUNAT (NIU, ZZ, KGM…; 10 gravado, 20 exonerado, 30 inafecto).
        Las categorías que no existan se crean. El precio de venta no se importa: lo fija cada compra. Hasta 5000 filas.{' '}
        {plantilla && <a href={plantilla} download="plantilla-productos.csv" className="font-medium text-marca underline-offset-2 hover:underline">Descargar plantilla</a>}
      </p>
      <label className="block">
        <span className="mb-1.5 block text-sm font-medium">Archivo CSV</span>
        <input type="file" accept=".csv,text/csv" className="campo file:mr-3 file:rounded file:border-0 file:bg-panel file:px-3 file:py-1 file:text-texto"
          onChange={(e) => elegir(e.target.files?.[0] ?? null)} />
      </label>
      {validando && <p className="text-sm text-tenue" role="status">Revisando el archivo…</p>}
      {error && <Aviso>{error}</Aviso>}
      {v && (v.errores.length > 0 ? (
        <div className="space-y-2">
          <Aviso>El archivo tiene {v.errores.length} error{v.errores.length === 1 ? '' : 'es'}. Corrígelo y vuelve a elegirlo: no se importó nada.</Aviso>
          <div className="max-h-64 overflow-auto rounded-md border border-borde">
            <table className="tabla">
              <thead><tr><th className="w-20">Fila</th><th>Problema</th></tr></thead>
              <tbody>{v.errores.map((e, i) => <tr key={i}><td className="tabular-nums">{e.fila}</td><td>{e.mensaje}</td></tr>)}</tbody>
            </table>
          </div>
        </div>
      ) : (
        <div className="space-y-3">
          <Aviso tipo="info">
            {v.filas} filas correctas: {v.nuevos} nuevos y {v.existentes} con un código que ya existe.
            {v.categoriasNuevas.length > 0 && ` Se crearán las categorías ${v.categoriasNuevas.join(', ')}.`}
          </Aviso>
          {v.existentes > 0 && (
            <Casilla texto={`Actualizar los ${v.existentes} productos que ya existen (si no, se omiten)`}
              checked={actualizar} onChange={(e) => setActualizar(e.target.checked)} />
          )}
        </div>
      ))}
      <div className="flex flex-wrap justify-end gap-2 border-t border-borde pt-4">
        <button type="button" className="btn-sec" onClick={onListo}>Cancelar</button>
        <button type="button" className="btn-pri" disabled={!v || v.errores.length > 0 || aImportar === 0 || importar.isPending}
          onClick={confirmar}>
          {importar.isPending ? 'Importando…' : `Importar ${aImportar} producto${aImportar === 1 ? '' : 's'}`}
        </button>
      </div>
    </div>
  )
}
