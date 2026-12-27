/** @type {import('tailwindcss').Config} */
// Temas claro y oscuro. Los componentes usan solo estos tokens semánticos, nunca colores sueltos;
// cada token es una variable CSS con un valor por tema (src/index.css). La clase "dark" en <html>
// elige el tema. ESLint rechaza colores fijos en los componentes.
const token = (nombre) => `rgb(var(--${nombre}) / <alpha-value>)`

export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  darkMode: 'class',
  theme: {
    extend: {
      colors: {
        fondo: token('fondo'),        // fondo de la página
        panel: token('panel'),        // tarjetas, barra lateral, tablas
        'panel-2': token('panel-2'),  // campos, cabeceras de tabla, hover
        borde: token('borde'),
        texto: token('texto'),
        tenue: token('tenue'),        // texto secundario (contraste AA sobre fondo y panel)
        marca: {
          DEFAULT: token('marca'),    // acento: acciones principales y estado activo
          fuerte: token('marca-fuerte'),
          suave: token('marca-suave'),
        },
        'sobre-marca': token('sobre-marca'), // texto encima de un fondo de marca
        aviso: { DEFAULT: token('aviso'), suave: token('aviso-suave') },
        peligro: { DEFAULT: token('peligro'), suave: token('peligro-suave') },
        info: { DEFAULT: token('info'), suave: token('info-suave') },
        velo: token('velo'),          // fondo detrás de un modal o del menú en móvil
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', 'sans-serif'],
      },
      boxShadow: {
        panel: 'var(--sombra-panel)',
      },
    },
  },
  plugins: [],
}
