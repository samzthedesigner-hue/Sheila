export default async function handler(req, res) {
  if (req.method !== "GET") {
    res.setHeader("Allow", "GET");
    return res.status(405).send("Method not allowed");
  }
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 25000);
  try {
    const upstream = await fetch("https://mint.gg/api/moving-packs/free/realistic-man", {
      headers: { "Accept": "model/gltf-binary, model/gltf+json, application/octet-stream, */*" },
      redirect: "follow",
      signal: controller.signal
    });
    if (!upstream.ok) {
      const detail = (await upstream.text()).slice(0, 500);
      return res.status(502).send("Character source returned HTTP " + upstream.status + ": " + detail);
    }
    const bytes = Buffer.from(await upstream.arrayBuffer());
    if (bytes.length < 12 || bytes.toString("ascii", 0, 4) !== "glTF") {
      const preview = bytes.toString("utf8", 0, Math.min(bytes.length, 400));
      return res.status(502).send("Character source did not return a GLB file: " + preview);
    }
    if (req.query?.format === "base64") {
      res.setHeader("Content-Type", "text/plain; charset=utf-8");
      res.setHeader("Cache-Control", "no-store");
      return res.status(200).send(bytes.toString("base64"));
    }
    res.setHeader("Content-Type", "model/gltf-binary");
    res.setHeader("Content-Length", String(bytes.length));
    res.setHeader("Cache-Control", "public, s-maxage=86400, stale-while-revalidate=604800");
    res.setHeader("Access-Control-Allow-Origin", "*");
    return res.status(200).send(bytes);
  } catch (error) {
    return res.status(502).send("Character proxy failed: " + (error.name === "AbortError" ? "upstream timed out" : error.message));
  } finally {
    clearTimeout(timeout);
  }
}