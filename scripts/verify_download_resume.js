#!/usr/bin/env node
/**
 * verify_download_resume.js — 本地可控断连下载验证台（2026-12-02 断流修复 Phase 3）
 *
 * 两种用法：
 * 1) 自检（默认）：启动支持 Range/If-Range 的 HTTP 服务器，前两次响应发送
 *    DROP_AFTER 字节后强制断开；参考客户端按「Range 续传 + 有界重试」下载
 *    并校验 SHA-256。验证协议语义与续传算法可重复执行。
 *      node scripts/verify_download_resume.js
 *
 * 2) 真机手工验证：常驻服务并打印 URL（局域网用 http://<PC-IP>:<port>/model.bin）。
 *      node scripts/verify_download_resume.js --serve
 *    ⚠ 当前 App 没有「任意 URL 下载」入口：要让端侧 DownloadWorker 指向本服务器，
 *    必须临时增加调试触发面（例如仅 debug 的 DRC 下载动作）。本轮未加该触发面，
 *    因此端侧真机路径未验证——只验证了协议/算法与服务器行为，如实登记。
 *
 * 退出码：自检通过 0，失败 1。
 */
const http = require('http');
const crypto = require('crypto');
const fs = require('fs');
const os = require('os');
const path = require('path');

const TOTAL_BYTES = 4 * 1024 * 1024;
const DROP_AFTER = 512 * 1024;
const ETAG = '"resume-harness-v1"';
const MAX_ATTEMPTS = 6;

let dropsRemaining = 2;

function bodyByte(i) {
  return (i * 31 + 7) % 256;
}

function expectedHash() {
  const h = crypto.createHash('sha256');
  const chunk = Buffer.alloc(64 * 1024);
  for (let offset = 0; offset < TOTAL_BYTES; offset += chunk.length) {
    const n = Math.min(chunk.length, TOTAL_BYTES - offset);
    for (let i = 0; i < n; i++) {
      chunk[i] = bodyByte(offset + i);
    }
    h.update(chunk.subarray(0, n));
  }
  return h.digest('hex');
}

function createServer() {
  return http.createServer((req, res) => {
    if (req.url !== '/model.bin') {
      res.writeHead(404);
      res.end();
      return;
    }

    const range = req.headers.range;
    const ifRange = req.headers['if-range'];
    let start = 0;
    let code = 200;

    if (range && (!ifRange || ifRange === ETAG)) {
      const match = /^bytes=(\d+)-$/.exec(range);
      if (match) {
        start = Number(match[1]);
        code = 206;
      }
    }

    if (start >= TOTAL_BYTES) {
      res.writeHead(416, {'Content-Range': `bytes */${TOTAL_BYTES}`});
      res.end();
      return;
    }

    const length = TOTAL_BYTES - start;
    const headers = {
      'Content-Type': 'application/octet-stream',
      'Content-Length': String(length),
      'Accept-Ranges': 'bytes',
      ETag: ETAG,
    };
    if (code === 206) {
      headers['Content-Range'] =
        `bytes ${start}-${TOTAL_BYTES - 1}/${TOTAL_BYTES}`;
    }
    res.writeHead(code, headers);

    const shouldDrop = dropsRemaining > 0;
    if (shouldDrop) {
      dropsRemaining--;
    }
    const limit = shouldDrop ? Math.min(DROP_AFTER, length) : length;
    const chunk = Buffer.alloc(64 * 1024);
    let sent = 0;

    function pump() {
      if (sent >= limit) {
        if (shouldDrop) {
          console.log(
            `[harness] dropped stream after ${sent} bytes (range start ${start})`,
          );
          res.destroy();
        } else {
          res.end();
        }
        return;
      }
      const n = Math.min(chunk.length, limit - sent);
      for (let i = 0; i < n; i++) {
        chunk[i] = bodyByte(start + sent + i);
      }
      sent += n;
      if (!res.write(chunk.subarray(0, n))) {
        res.once('drain', pump);
      } else {
        setImmediate(pump);
      }
    }
    pump();
  });
}

function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms));
}

function hashFile(file) {
  return new Promise((resolve, reject) => {
    const hash = crypto.createHash('sha256');
    const stream = fs.createReadStream(file);
    stream.on('data', data => hash.update(data));
    stream.on('end', () => resolve(hash.digest('hex')));
    stream.on('error', reject);
  });
}

async function referenceDownload(url) {
  const file = path.join(os.tmpdir(), `resume-harness-${process.pid}.bin`);
  for (let attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
    const existing = fs.existsSync(file) ? fs.statSync(file).size : 0;
    const headers = {'Accept-Encoding': 'identity'};
    if (existing > 0) {
      headers.Range = `bytes=${existing}-`;
      headers['If-Range'] = ETAG;
    }

    let res;
    try {
      res = await fetch(url, {headers});
    } catch (error) {
      console.log(
        `[harness] attempt ${attempt + 1}: connect failed (${error.message})`,
      );
      await sleep(100);
      continue;
    }

    if (res.status === 416) {
      console.log(`[harness] attempt ${attempt + 1}: 416, dropping partial`);
      fs.rmSync(file, {force: true});
      await sleep(100);
      continue;
    }
    if (!res.ok) {
      throw new Error(`HTTP ${res.status}`);
    }

    if (res.status === 200) {
      fs.rmSync(file, {force: true});
    }
    const mode = res.status === 206 ? 'a' : 'w';
    const out = fs.openSync(file, mode);
    let truncated = false;
    try {
      const reader = res.body.getReader();
      for (;;) {
        const {done, value} = await reader.read();
        if (done) {
          break;
        }
        fs.writeSync(out, Buffer.from(value));
      }
    } catch (error) {
      truncated = true;
      console.log(
        `[harness] attempt ${attempt + 1}: stream interrupted at ${fs.statSync(file).size} bytes`,
      );
    } finally {
      fs.closeSync(out);
    }

    if (!truncated) {
      const size = fs.statSync(file).size;
      if (size === TOTAL_BYTES) {
        return {file, attempts: attempt + 1, hash: await hashFile(file)};
      }
      console.log(
        `[harness] attempt ${attempt + 1}: size ${size} != ${TOTAL_BYTES}, resuming`,
      );
    }
    await sleep(100);
  }
  fs.rmSync(file, {force: true});
  throw new Error(`download did not converge after ${MAX_ATTEMPTS} attempts`);
}

async function main() {
  const serveOnly = process.argv.includes('--serve');
  const server = createServer();
  await new Promise(resolve => server.listen(0, '0.0.0.0', resolve));
  const {port} = server.address();
  const url = `http://127.0.0.1:${port}/model.bin`;
  console.log(`[harness] serving ${url}`);
  console.log(`[harness] LAN URL: http://<PC-IP>:${port}/model.bin`);

  if (serveOnly) {
    console.log('[harness] --serve mode: Ctrl+C to stop');
    return;
  }

  const expected = expectedHash();
  const result = await referenceDownload(url);
  try {
    const size = fs.statSync(result.file).size;
    if (size !== TOTAL_BYTES) {
      throw new Error(`size mismatch: ${size} != ${TOTAL_BYTES}`);
    }
    if (result.hash !== expected) {
      throw new Error(`sha256 mismatch: ${result.hash} != ${expected}`);
    }
    console.log(
      `[harness] PASS attempts=${result.attempts} size=${size} sha256=${result.hash}`,
    );
  } finally {
    fs.rmSync(result.file, {force: true});
    server.close();
  }
}

main().catch(error => {
  console.error('[harness] FAIL', error);
  process.exit(1);
});
