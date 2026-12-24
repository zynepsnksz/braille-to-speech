// Görüntü işleme modülünün yerine geçen SAHTE sunucu: görüntüyü çözmez, sabit yanıt verir.
// Kullanım: node araclar/sahte-sunucu.js [mod] [port] [adres]
//   mod  : tamam | bulunamadi | hata | bozuk | yavas   (varsayılan: tamam)
//   adres: 127.0.0.1 (varsayılan, emülatör için yeterli) ya da gerçek telefon için 0.0.0.0
const http = require("http");

const [mode = "tamam", port = "8000", host = "127.0.0.1"] = process.argv.slice(2);

const text = "Sahte sunucudan gelen deneme metni: şğıİöçü 123.";
const replies = {
  tamam: [200, JSON.stringify({
    success: true,
    text,
    confidence: 0.64,
    characters: [...text].map((char) => ({ char, confidence: char === "ğ" ? 0.35 : 0.95 })),
    message: null,
  })],
  bulunamadi: [200, JSON.stringify({ success: false, text: "", message: "Görüntü bulanık, yeniden çekin." })],
  hata: [500, "{}"],
  bozuk: [200, "<html>bu JSON değil</html>"],
};
replies.yavas = replies.tamam;
if (!replies[mode]) {
  console.error(`Bilinmeyen mod: ${mode}`);
  process.exit(1);
}

http.createServer((req, res) => {
  const parts = [];
  req.on("data", (d) => parts.push(d));
  req.on("end", () => {
    const body = Buffer.concat(parts);
    const send = (status, content) => {
      res.writeHead(status, { "Content-Type": "application/json; charset=utf-8" });
      res.end(content);
      console.log(`${req.method} ${req.url} ${body.length} bayt -> ${status}`);
    };
    if (req.method === "GET" && req.url === "/health") return send(200, "{}");
    if (req.method !== "POST" || req.url !== "/recognize") return send(404, "{}");

    const start = body.indexOf(Buffer.from([0xff, 0xd8, 0xff]));
    if (start < 0 || !body.includes('name="image"')) return send(400, "{}");
    setTimeout(() => send(...replies[mode]), mode === "yavas" ? 40_000 : 300);
  });
}).listen(Number(port), host, () => console.log(`Sahte sunucu (${mode}): http://${host}:${port}`));
