import express from "express";
import { GoogleGenAI, GenerateContentResponse } from "@google/genai";

const app = express();
app.disable("x-powered-by");
app.use(express.json({ limit: "64kb" }));

const port = Number(process.env.PORT || 3000);
const apiKey = process.env.GEMINI_API_KEY;
const ai = apiKey ? new GoogleGenAI({ apiKey }) : null;

type TaskType = "HEADLINE" | "ARTICLE" | "PRESENTER_SCRIPT" | "TOPIC_SEARCH" | "FACT_CHECK";
type Source = { title: string; url: string };

function extractSources(response: GenerateContentResponse): Source[] {
  const chunks = response.candidates?.[0]?.groundingMetadata?.groundingChunks ?? [];
  const seen = new Set<string>();
  const sources: Source[] = [];
  for (const chunk of chunks) {
    const url = chunk.web?.uri;
    if (!url || !/^https?:\/\//i.test(url) || seen.has(url)) continue;
    seen.add(url);
    sources.push({ title: chunk.web?.title || url, url });
  }
  return sources;
}

function parseDraft(text: string) {
  const clean = text.trim().replace(/^```json\s*/i, "").replace(/\s*```$/, "");
  try {
    const start = clean.indexOf("{");
    const end = clean.lastIndexOf("}");
    if (start >= 0 && end > start) return JSON.parse(clean.slice(start, end + 1));
  } catch {}
  return { bodyText: text };
}

async function editorial(task: TaskType, query: string, regionScope: string) {
  if (!ai) throw new Error("Server belum dikonfigurasi: GEMINI_API_KEY belum tersedia.");
  const instructions = `Anda adalah redaktur pendamping InfoKini. Tulis dalam Bahasa Indonesia. Gunakan Google Search untuk mencari dan memeriksa sumber. Jangan pernah mengarang fakta, tanggal, angka, kutipan, narasumber atau URL. Bedakan fakta yang ditemukan, klaim yang belum terbukti, dan saran redaksional. Jika bukti kurang, tulis 'Perlu verifikasi lapangan lebih lanjut'. Jangan mengaku sebuah fakta terverifikasi bila sumber tidak mendukungnya. Hasilkan JSON dengan kunci headline, bodyText, presenterCue, factCheckVerdict. Semua draf wajib disetujui manusia.`;
  const prompts: Record<TaskType, string> = {
    HEADLINE: `Cakupan ${regionScope}. Buat alternatif judul yang faktual dan ringkasan singkat dari informasi berikut: ${query}`,
    ARTICLE: `Cakupan ${regionScope}. Susun draf berita 5W+1H. Tandai informasi yang belum tersedia; jangan mengisi dengan tebakan. Informasi: ${query}`,
    PRESENTER_SCRIPT: `Cakupan ${regionScope}. Susun naskah presenter yang hanya memuat fakta bersumber dan tandai hal yang belum terverifikasi. Informasi: ${query}`,
    TOPIC_SEARCH: `Cakupan ${regionScope}. Temukan topik dan perkembangan berita relevan dari sumber yang dapat dibuka. Jelaskan waktu terbit jika tersedia. Topik: ${query}`,
    FACT_CHECK: `Cakupan ${regionScope}. Periksa klaim berikut. Berikan putusan hati-hati, bukti pendukung/penyangkal, dan hal yang belum dapat dipastikan. Klaim: ${query}`
  };
  const response = await ai.models.generateContent({
    model: "gemini-2.5-flash",
    contents: prompts[task],
    config: {
      systemInstruction: instructions,
      tools: [{ googleSearch: {} }]
    }
  });
  const parsed = parseDraft(response.text || "");
  return {
    headline: typeof parsed.headline === "string" ? parsed.headline : "",
    bodyText: typeof parsed.bodyText === "string" ? parsed.bodyText : response.text || "",
    presenterCue: typeof parsed.presenterCue === "string" ? parsed.presenterCue : "",
    factCheckVerdict: typeof parsed.factCheckVerdict === "string" ? parsed.factCheckVerdict : "",
    sources: extractSources(response),
    disclaimer: "Draf AI bukan verifikasi final. Redaktur wajib membuka sumber dan memeriksa fakta sebelum publikasi."
  };
}

app.get("/health", (_req, res) => {
  res.json({ ok: true, service: "InfoKini AI Editorial API", configured: Boolean(ai) });
});

app.post(["/api/news/draft", "/api/news/discover", "/api/news/fact-check"], async (req, res) => {
  const query = typeof req.body?.query === "string" ? req.body.query.trim() : "";
  const regionScope = typeof req.body?.regionScope === "string" ? req.body.regionScope : "Nasional Indonesia";
  const requested = String(req.body?.taskType || "HEADLINE").toUpperCase();
  const allowed: TaskType[] = ["HEADLINE", "ARTICLE", "PRESENTER_SCRIPT", "TOPIC_SEARCH", "FACT_CHECK"];
  const task = (allowed.includes(requested as TaskType) ? requested : "HEADLINE") as TaskType;
  if (!query) {
    res.status(400).json({ error: "Parameter query wajib diisi." });
    return;
  }
  if (query.length > 12000) {
    res.status(413).json({ error: "Topik terlalu panjang. Maksimal 12.000 karakter." });
    return;
  }
  try {
    res.json(await editorial(task, query, regionScope));
  } catch (error) {
    const message = error instanceof Error ? error.message : "Kesalahan server AI.";
    console.error("Editorial request failed:", message);
    res.status(500).json({ error: message.includes("GEMINI_API_KEY") ? message : "Layanan AI gagal memproses permintaan. Periksa konfigurasi server dan coba lagi." });
  }
});

app.listen(port, "0.0.0.0", () => {
  console.log(`InfoKini AI API listening on port ${port}`);
});
