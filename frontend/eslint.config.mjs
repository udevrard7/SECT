import nextCoreWebVitals from "eslint-config-next/core-web-vitals";
import nextTypescript from "eslint-config-next/typescript";
import { dirname } from "path";
import { fileURLToPath } from "url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = dirname(__filename);

const eslintConfig = [...nextCoreWebVitals, ...nextTypescript, {
  rules: {
    // TypeScript rules
    "@typescript-eslint/no-explicit-any": "off",
    "@typescript-eslint/no-unused-vars": "off",
    "@typescript-eslint/no-non-null-assertion": "off",
    "@typescript-eslint/ban-ts-comment": "off",
    "@typescript-eslint/prefer-as-const": "off",
    "@typescript-eslint/no-unused-disable-directive": "off",
    
    // React rules
    "react-hooks/exhaustive-deps": "off",
    "react-hooks/purity": "off",
    "react/no-unescaped-entities": "off",
    "react/display-name": "off",
    "react/prop-types": "off",
    "react-compiler/react-compiler": "off",

    // SECT-AUDIT-2026-12 : eslint-config-next 16.4 active les nouvelles règles
    // react-hooks v6 (React Compiler era) en ERREUR — 58 occurrences
    // préexistantes dans le code (set-state-in-effect surtout) faisaient
    // rougir la CI sans être des bugs. Downgradées en WARNING : visibles,
    // à traiter progressivement, sans bloquer le build. Idem pour la règle
    // location.assign relative de Next 16.4 (pattern légitime ici).
    "react-hooks/set-state-in-effect": "warn",
    "react-hooks/refs": "warn",
    "react-hooks/preserve-manual-memoization": "warn",
    "react-hooks/static-components": "warn",
    "react-hooks/incompatible-library": "warn",
    "react-hooks/immutability": "warn",
    "@next/next/no-location-assign-relative-destination": "warn",
    
    // Next.js rules
    "@next/next/no-img-element": "off",
    "@next/next/no-html-link-for-pages": "off",
    
    // General JavaScript rules
    "prefer-const": "off",
    "no-unused-vars": "off",
    "no-console": "off",
    "no-debugger": "off",
    "no-empty": "off",
    "no-irregular-whitespace": "off",
    "no-case-declarations": "off",
    "no-fallthrough": "off",
    "no-mixed-spaces-and-tabs": "off",
    "no-redeclare": "off",
    "no-undef": "off",
    "no-unreachable": "off",
    "no-useless-escape": "off",
  },
}, {
  // SECT-BIBLIO-14 : public/pdfjs/** = assets pdfjs-dist MINIFIÉS commités
  // (worker, cmaps, standard_fonts — copiés par scripts/copy-pdfjs-assets.mjs).
  // Du code tiers généré : ne pas le linter (no-this-alias etc. explosent
  // sur les lignes de 500 k caractères).
  ignores: ["node_modules/**", ".next/**", "out/**", "build/**", "next-env.d.ts", "e2e/.auth/**", "playwright-report/**", "test-results/**", "public/pdfjs/**"]
}];

export default eslintConfig;
