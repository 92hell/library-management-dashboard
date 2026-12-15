// A fake SMTP server for the end-to-end tests: accepts every message the app sends (no TLS, no
// login), keeps it in memory and shows it at GET /messages on a small HTTP server, so a test can
// read the password-reset email and follow its link. Started by playwright.config.js. Test only.
import http from 'node:http';
import net from 'node:net';

const smtpPort = Number(process.env.E2E_SMTP_PORT ?? 2525);
const mailboxPort = Number(process.env.E2E_MAILBOX_PORT ?? 8098);
const messages = [];

/** The address inside "MAIL FROM:<a@b>" / "RCPT TO:<a@b>". */
const address = (line) => (line.match(/<([^>]*)>/)?.[1] ?? line.split(':').slice(1).join(':')).trim().toLowerCase();

function decodeQuotedPrintable(text) {
  return text.replace(/=\r?\n/g, '').replace(/=([0-9A-F]{2})/gi, (_, hex) => String.fromCharCode(parseInt(hex, 16)));
}

/** Subject and plain-text body of a single-part message, transfer encoding undone. */
function parse(raw) {
  const split = raw.indexOf('\n\n');
  const head = split < 0 ? raw : raw.slice(0, split);
  const body = split < 0 ? '' : raw.slice(split + 2);
  const header = (name) => head.match(new RegExp(`^${name}:\\s*(.*)$`, 'im'))?.[1]?.trim() ?? '';
  const encoding = header('Content-Transfer-Encoding').toLowerCase();
  const text = encoding === 'quoted-printable' ? decodeQuotedPrintable(body)
    : encoding === 'base64' ? Buffer.from(body.replace(/\s/g, ''), 'base64').toString('utf8')
      : body;
  return { subject: header('Subject'), text };
}

net.createServer((socket) => {
  socket.setEncoding('utf8');
  let buffer = '';
  let inData = false;
  let current = { from: null, to: [], raw: '' };
  const reply = (line) => socket.write(`${line}\r\n`);
  reply('220 fake-smtp ready');
  socket.on('data', (chunk) => {
    buffer += chunk;
    let end;
    while ((end = buffer.indexOf('\r\n')) >= 0) {
      const line = buffer.slice(0, end);
      buffer = buffer.slice(end + 2);
      if (inData) {
        if (line === '.') {
          inData = false;
          messages.push({ from: current.from, to: current.to, ...parse(current.raw) });
          current = { from: null, to: [], raw: '' };
          reply('250 OK: queued');
        } else {
          current.raw += `${line.startsWith('..') ? line.slice(1) : line}\n`;
        }
        continue;
      }
      const command = line.slice(0, 4).toUpperCase();
      if (command === 'EHLO') socket.write('250-fake-smtp\r\n250 8BITMIME\r\n');
      else if (command === 'HELO') reply('250 fake-smtp');
      else if (command === 'MAIL') { current.from = address(line); reply('250 OK'); }
      else if (command === 'RCPT') { current.to.push(address(line)); reply('250 OK'); }
      else if (command === 'DATA') { inData = true; reply('354 End data with <CR><LF>.<CR><LF>'); }
      else if (command === 'RSET') { current = { from: null, to: [], raw: '' }; reply('250 OK'); }
      else if (command === 'NOOP') reply('250 OK');
      else if (command === 'QUIT') { reply('221 Bye'); socket.end(); }
      else reply('502 Command not implemented');
    }
  });
  socket.on('error', () => {});
}).listen(smtpPort);

http.createServer((request, response) => {
  if (request.url === '/messages') {
    response.writeHead(200, { 'Content-Type': 'application/json' });
    response.end(JSON.stringify(messages));
  } else {
    response.writeHead(request.url === '/health' ? 200 : 404);
    response.end();
  }
}).listen(mailboxPort);
