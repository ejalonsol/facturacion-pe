export function ProximamentePage({ titulo, descripcion }: { titulo: string; descripcion: string }) {
  return (
    <div className="max-w-2xl">
      <h1 className="border-b border-borde pb-5 text-3xl font-semibold tracking-tight">{titulo}</h1>
      <div className="tarjeta mt-6 p-6">
        <p className="font-semibold">Este módulo llega en una próxima fase.</p>
        <p className="mt-1 text-tenue">{descripcion}</p>
      </div>
    </div>
  )
}
