// Basit yük testi (ek paket gerektirmez, Node 18+): sabit sayıda eşzamanlı bağlantıyla süre boyunca GET atar.
//
//   node deploy/load-test.mjs <url> [eşzamanlı=50] [saniye=15]
//
// Örnek (backend menü API'si; jeton ayarlardaki qr_token değeridir):
//   node deploy/load-test.mjs "http://localhost:8080/api/menu/RESTORAN?t=JETON" 50 15
// Örnek (frontend menü sayfası):
//   node deploy/load-test.mjs "http://localhost:3000/RESTORAN/menu?t=JETON" 50 15
//
// Uyarı: yalnızca kendi sistemini test et. Test aracı hedefle aynı makinedeyse rakamlar gerçek değerden düşük çıkar.
// Referans (geliştirme makinesi, 8 çekirdek): backend menü API'si ~500 istek/sn, frontend menü sayfası ~25 sayfa/sn.

const [url, conc = "50", secs = "15"] = process.argv.slice(2);
if (!url) {
  console.error("Kullanım: node deploy/load-test.mjs <url> [eşzamanlı=50] [saniye=15]");
  process.exit(1);
}
const concurrency = Number(conc);
const seconds = Number(secs);
const end = Date.now() + seconds * 1000;
const latencies = [];
let ok = 0;
let failed = 0;
let bytes = 0;

async function worker() {
  while (Date.now() < end) {
    const started = performance.now();
    try {
      const res = await fetch(url);
      const size = (await res.arrayBuffer()).byteLength; // await'ten sonra topla: eşzamanlı işçiler toplamı ezmesin
      bytes += size;
      res.status === 200 ? ok++ : failed++;
    } catch {
      failed++;
    }
    latencies.push(performance.now() - started);
  }
}

await Promise.all(Array.from({ length: concurrency }, worker));
latencies.sort((a, b) => a - b);
const pct = (q) => latencies[Math.min(latencies.length - 1, Math.floor(latencies.length * q))].toFixed(0);
console.log(
  JSON.stringify({
    eşzamanlı: concurrency,
    istekPerSn: Math.round((ok + failed) / seconds),
    başarılı: ok,
    hatalı: failed,
    p50ms: pct(0.5),
    p95ms: pct(0.95),
    p99ms: pct(0.99),
    mbPerSn: (bytes / seconds / 1e6).toFixed(1),
  }),
);
