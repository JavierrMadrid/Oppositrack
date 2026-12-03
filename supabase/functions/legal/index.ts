/**
 * Supabase Edge Function: legal
 *
 * Sirve las páginas legales públicas con Content-Type text/html.
 * El contenido se mantiene en el bucket público `legal` para poder editarlo
 * sin redesplegar la función.
 *
 * Rutas:
 *   /functions/v1/legal?doc=privacy
 *   /functions/v1/legal?doc=terms
 *   /functions/v1/legal?doc=index
 *
 * Despliegue:
 *   supabase functions deploy legal --use-api
 */

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const STORAGE_BASE = `${SUPABASE_URL}/storage/v1/object/public/legal`;

const DOCS: Record<string, string> = {
  index: "index.html",
  privacy: "privacy.html",
  terms: "terms.html",
};

function htmlResponse(html: string, status = 200): Response {
  return new Response(html, {
    status,
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "public, max-age=300",
    },
  });
}

Deno.serve(async (req: Request) => {
  const doc = new URL(req.url).searchParams.get("doc") ?? "index";
  const file = DOCS[doc];

  if (!file) {
    return htmlResponse("<h1>Documento no encontrado</h1>", 404);
  }

  const [htmlResult, cssResult] = await Promise.all([
    fetch(`${STORAGE_BASE}/${file}`),
    fetch(`${STORAGE_BASE}/styles.css`),
  ]);

  if (!htmlResult.ok) {
    return htmlResponse("<h1>Documento no disponible</h1>", 502);
  }

  let html = await htmlResult.text();
  const css = cssResult.ok ? await cssResult.text() : "";

  html = html.replace(
    '<link rel="stylesheet" href="styles.css">',
    `<style>${css}</style>`,
  );
  html = html
    .replaceAll('href="index.html"', 'href="?doc=index"')
    .replaceAll('href="privacy.html"', 'href="?doc=privacy"')
    .replaceAll('href="terms.html"', 'href="?doc=terms"');

  return htmlResponse(html);
});
