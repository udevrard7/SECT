import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // SECT-AUDIT-2026-12 (B2) : ignoreBuildErrors RETIRÉ — tsc --noEmit passe
  // propre ; masquer les erreurs de typage pouvait cacher des régressions
  // sécurité (gestion de rôles/tokens) jusqu'à la prod.
  typescript: {
    ignoreBuildErrors: false,
  },
  reactStrictMode: true,
  // SECT-AUDIT-2026-12 (B1) : ne pas exposer X-Powered-By: Next.js.
  poweredByHeader: false,
  // CLEANUP (audit 2026-09) : unpdf/pdfjs-dist/mammoth retirés — seul
  // src/lib/text-extraction.ts (supprimé, code mort) les utilisait.
  // La génération PDF passe par @react-pdf/renderer (routes /api/**/pdf).
  images: {
    // SECT-AUDIT-2026-12 (M3) : hostnames ÉPINGLÉS (avant : wildcards
    // **.r2.cloudflarestorage.com / **.onrender.com / **.vercel.app —
    // n'importe quel bucket R2 / app Render / site vercel.app était un host
    // valide pour l'optimiseur d'images Next = Server-Side Image Fetching
    // arbitraire via toute URL d'image contrôlable par l'utilisateur).
    remotePatterns: [
      // Bucket R2 SECT uniquement (couvertures bibliothèque, avatars).
      { protocol: "https", hostname: "d660691a2e73198bf41951c45f92e86b.r2.cloudflarestorage.com" },
      { protocol: "https", hostname: "pub-d660691a2e73198bf41951c45f92e86b.r2.dev" },
      // Domaines SECT.
      { protocol: "https", hostname: "sect.ftci.fr" },
      { protocol: "https", hostname: "api.sect.ftci.fr" },
    ],
  },
  // BUGFIX (QUOTA-FIX-1) : rewrites /api/* → Render déplacés vers vercel.json.
  // Raison : les rewrites afterFiles de next.config.ts s'exécutent APRÈS le
  // middleware Edge → chaque /api/* réveillait le middleware (compté comme
  // Function Invocation sur Vercel). Avec vercel.json rewrites, le routage
  // /api/* → Render se fait au niveau CDN pur (0 invocation middleware, 0 CPU).
  // Le cookie httpOnly est forwardé nativement par le CDN Vercel.
  //
  // DEV LOCAL (SECT-LOCAL-DEV) : en `next dev`, vercel.json n'est PAS appliqué.
  // Sans rewrite, les appels /api/* (documents, epreuves, sessions…) 404.
  // On ajoute donc un rewrite DEV-ONLY qui proxy /api/* → backend Go local.
  // afterFiles = Next.js vérifie d'abord les routes existantes (go-auth/*, PDF
  // routes) puis fallback sur le proxy. Aucun impact en production (gated par
  // NODE_ENV === 'development').
  async rewrites() {
    if (process.env.NODE_ENV === "development") {
      const backendUrl = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";
      return [
        {
          source: "/api/:path*",
          destination: `${backendUrl}/api/:path*`,
        },
      ];
    }
    return [];
  },
};

export default nextConfig;
