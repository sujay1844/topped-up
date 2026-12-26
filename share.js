// Serves the latest build at one unguessable address and nothing else. Tailscale Funnel makes it public.
const fs = require('fs'), http = require('http'), path = require('path');
const file = name => path.join(__dirname, name);
const address = `/${fs.readFileSync(file('.share-token'), 'utf8').trim()}/topped-up.apk`;

http.createServer((request, response) => {
  if (request.url !== address || !['GET', 'HEAD'].includes(request.method) || !fs.existsSync(file('out/topped-up.apk'))) return response.writeHead(404).end();
  const app = fs.readFileSync(file('out/topped-up.apk'));
  response.writeHead(200, {
    'Content-Type': 'application/vnd.android.package-archive',
    'Content-Disposition': 'attachment; filename="topped-up.apk"',
    'Content-Length': app.length,
    'Cache-Control': 'no-store',
  });
  response.end(request.method === 'HEAD' ? undefined : app);
}).listen(18799, '127.0.0.1', () => console.log('sharing ready'));
