import js from '@eslint/js'
import globals from 'globals'
import reactHooks from 'eslint-plugin-react-hooks'
import tseslint from 'typescript-eslint'

export default tseslint.config(
  { ignores: ['dist', 'node_modules'] },
  {
    files: ['**/*.{ts,tsx}'],
    extends: [js.configs.recommended, ...tseslint.configs.recommended],
    languageOptions: { ecmaVersion: 2022, globals: globals.browser },
    plugins: { 'react-hooks': reactHooks },
    rules: {
      ...reactHooks.configs.recommended.rules,
      '@typescript-eslint/no-unused-vars': ['error', { argsIgnorePattern: '^_' }],
      eqeqeq: ['error', 'smart'],
    },
  },
  {
    // Los componentes no llaman a la API: usan las funciones de api.ts y los hooks de su módulo.
    files: ['src/**/*.tsx'],
    rules: {
      'no-restricted-imports': ['error', {
        paths: [
          { name: '../../lib/api', importNames: ['api'], message: 'Usa features/<modulo>/api.ts o hooks.ts' },
          { name: '../lib/api', importNames: ['api'], message: 'Usa features/<modulo>/api.ts o hooks.ts' },
        ],
      }],
      'no-restricted-globals': ['error', { name: 'fetch', message: 'Usa features/<modulo>/api.ts' }],
      // Los dos temas dependen de que los componentes usen solo los tokens de tailwind.config.js.
      'no-restricted-syntax': ['error', ...[
        String.raw`/\[#[0-9a-fA-F]{3,8}\]|#[0-9a-fA-F]{6}\b|\b(bg|text|border|ring|from|to|via|fill|stroke|outline|divide|placeholder|accent)-(black|white|slate|gray|zinc|neutral|stone|red|orange|amber|yellow|lime|green|emerald|teal|cyan|sky|blue|indigo|violet|purple|fuchsia|pink|rose)\b/`,
      ].flatMap((regex) => [
        { selector: `Literal[value=${regex}]`, message: 'Color fijo: usa los tokens del tema (bg-panel, text-tenue, text-marca…)' },
        { selector: `TemplateElement[value.raw=${regex}]`, message: 'Color fijo: usa los tokens del tema (bg-panel, text-tenue, text-marca…)' },
      ])],
    },
  },
)
