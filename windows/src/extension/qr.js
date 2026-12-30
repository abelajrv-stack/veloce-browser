"use strict";

/* Minimal ISO/IEC 18004 Byte-Mode QR Code Encoder (Versions 1..10, ECC-L) — 100% offline */
window.VeloceQR = (function () {
  const EXP = new Uint8Array(512);
  const LOG = new Uint8Array(256);
  let x = 1;
  for (let i = 0; i < 255; i++) {
    EXP[i] = x;
    LOG[x] = i;
    x = x & 0x80 ? ((x << 1) ^ 0x11d) & 0xff : (x << 1) & 0xff;
  }
  for (let i = 255; i < 512; i++) EXP[i] = EXP[i - 255];

  function gfMul(a, b) {
    return a === 0 || b === 0 ? 0 : EXP[LOG[a] + LOG[b]];
  }

  function rsGenerator(degree) {
    let poly = [1];
    for (let i = 0; i < degree; i++) {
      const next = new Array(poly.length + 1).fill(0);
      for (let j = 0; j < poly.length; j++) {
        next[j] ^= poly[j];
        next[j + 1] ^= gfMul(poly[j], EXP[i]);
      }
      poly = next;
    }
    return poly;
  }

  function rsRemainder(data, ecLen) {
    const gen = rsGenerator(ecLen);
    const res = new Uint8Array(ecLen);
    for (const b of data) {
      const factor = b ^ res[0];
      res.copyWithin(0, 1);
      res[ecLen - 1] = 0;
      for (let i = 0; i < ecLen; i++) res[i] ^= gfMul(gen[i + 1], factor);
    }
    return res;
  }

  // [version, totalCodewords, ecPerBlock, numBlocks, alignCoords]
  const VERSIONS = [
    null,
    [1, 26, 7, 1, []],
    [2, 44, 10, 1, [6, 18]],
    [3, 70, 15, 1, [6, 22]],
    [4, 100, 20, 1, [6, 26]],
    [5, 134, 26, 1, [6, 30]],
    [6, 172, 18, 2, [6, 34]],
    [7, 196, 20, 2, [6, 22, 38]],
    [8, 242, 24, 2, [6, 24, 42]],
    [9, 292, 30, 2, [6, 26, 46]],
    [10, 346, 18, 4, [6, 28, 50]]
  ];

  function encode(text) {
    const bytes = new TextEncoder().encode(text.slice(0, 250));
    let ver = 1;
    for (; ver <= 10; ver++) {
      const [, total, ecPer, blocks] = VERSIONS[ver];
      const dataCap = total - ecPer * blocks;
      const lenBits = ver <= 9 ? 8 : 16;
      const neededBits = 4 + lenBits + bytes.length * 8;
      if (Math.ceil(neededBits / 8) <= dataCap) break;
    }
    if (ver > 10) ver = 10;

    const [, totalCW, ecPerBlock, numBlocks, align] = VERSIONS[ver];
    const dataCap = totalCW - ecPerBlock * numBlocks;

    // Build bit stream
    const bits = [];
    const pushBits = (val, n) => { for (let i = n - 1; i >= 0; i--) bits.push((val >> i) & 1); };
    pushBits(0b0100, 4); // Byte mode
    pushBits(bytes.length, ver <= 9 ? 8 : 16);
    for (const b of bytes) pushBits(b, 8);
    for (let i = 0; i < 4 && bits.length < dataCap * 8; i++) bits.push(0);
    while (bits.length % 8 !== 0) bits.push(0);

    const codewords = [];
    for (let i = 0; i < bits.length; i += 8) {
      let v = 0;
      for (let j = 0; j < 8; j++) v = (v << 1) | bits[i + j];
      codewords.push(v);
    }
    const pads = [0xec, 0x11];
    let pi = 0;
    while (codewords.length < dataCap) codewords.push(pads[pi++ & 1]);

    // Split into blocks & interleave
    const shortBlockLen = Math.floor(dataCap / numBlocks);
    const numLongBlocks = dataCap % numBlocks;
    const dataBlocks = [];
    const ecBlocks = [];
    let offset = 0;
    for (let b = 0; b < numBlocks; b++) {
      const len = shortBlockLen + (b >= numBlocks - numLongBlocks ? 1 : 0);
      const slice = codewords.slice(offset, offset + len);
      offset += len;
      dataBlocks.push(slice);
      ecBlocks.push(rsRemainder(slice, ecPerBlock));
    }

    const finalBytes = [];
    const maxDataLen = shortBlockLen + (numLongBlocks > 0 ? 1 : 0);
    for (let i = 0; i < maxDataLen; i++) {
      for (let b = 0; b < numBlocks; b++) if (i < dataBlocks[b].length) finalBytes.push(dataBlocks[b][i]);
    }
    for (let i = 0; i < ecPerBlock; i++) {
      for (let b = 0; b < numBlocks; b++) finalBytes.push(ecBlocks[b][i]);
    }

    // Matrix setup
    const size = ver * 4 + 17;
    const mod = Array.from({ length: size }, () => new Int8Array(size)); // 0=empty, 1=black, -1=white
    const isFunc = Array.from({ length: size }, () => new Uint8Array(size));

    const setF = (r, c, dark) => {
      if (r >= 0 && c >= 0 && r < size && c < size) {
        mod[r][c] = dark ? 1 : -1;
        isFunc[r][c] = 1;
      }
    };

    const drawFinder = (r0, c0) => {
      for (let dr = -1; dr <= 7; dr++) {
        for (let dc = -1; dc <= 7; dc++) {
          const d = Math.max(Math.abs(dr - 3), Math.abs(dc - 3));
          setF(r0 + dr, c0 + dc, d === 0 || d === 1 || d === 3);
        }
      }
    };
    drawFinder(0, 0);
    drawFinder(0, size - 7);
    drawFinder(size - 7, 0);

    for (let i = 8; i < size - 8; i++) {
      setF(6, i, i % 2 === 0);
      setF(i, 6, i % 2 === 0);
    }

    for (let i = 0; i < align.length; i++) {
      for (let j = 0; j < align.length; j++) {
        const ar = align[i], ac = align[j];
        if (isFunc[ar][ac]) continue;
        for (let dr = -2; dr <= 2; dr++) {
          for (let dc = -2; dc <= 2; dc++) {
            const d = Math.max(Math.abs(dr), Math.abs(dc));
            setF(ar + dr, ac + dc, d === 0 || d === 2);
          }
        }
      }
    }

    // Reserve format info (ECC-L = 01, Mask 0 = 000 => 15-bit format 0x77C4)
    const fmt = 0x77c4;
    for (let i = 0; i <= 5; i++) setF(8, i, ((fmt >> (14 - i)) & 1) === 1);
    setF(8, 7, ((fmt >> 8) & 1) === 1);
    setF(8, 8, ((fmt >> 7) & 1) === 1);
    setF(7, 8, ((fmt >> 6) & 1) === 1);
    for (let i = 9; i < 15; i++) setF(14 - i, 8, ((fmt >> (14 - i)) & 1) === 1);
    for (let i = 0; i < 8; i++) setF(8, size - 1 - i, ((fmt >> i) & 1) === 1);
    for (let i = 8; i < 15; i++) setF(size - 15 + i, 8, ((fmt >> i) & 1) === 1);
    setF(size - 8, 8, true); // dark module

    if (ver >= 7) {
      const verBitsTable = { 7: 0x07c94, 8: 0x085bc, 9: 0x09a99, 10: 0x0a4d3 };
      const vb = verBitsTable[ver];
      for (let i = 0; i < 18; i++) {
        const bit = ((vb >> i) & 1) === 1;
        const a = Math.floor(i / 3), b = size - 11 + (i % 3);
        setF(a, b, bit);
        setF(b, a, bit);
      }
    }

    // Place data bits with mask 0 ((r + c) % 2 === 0)
    let bitIdx = 0;
    const totalBits = finalBytes.length * 8;
    for (let right = size - 1; right >= 1; right -= 2) {
      if (right === 6) right = 5;
      for (let vert = 0; vert < size; vert++) {
        const up = ((right + 1) & 2) === 0;
        const r = up ? size - 1 - vert : vert;
        for (let j = 0; j < 2; j++) {
          const c = right - j;
          if (isFunc[r][c]) continue;
          let dark = false;
          if (bitIdx < totalBits) {
            dark = ((finalBytes[bitIdx >> 3] >> (7 - (bitIdx & 7))) & 1) === 1;
          }
          bitIdx++;
          if ((r + c) % 2 === 0) dark = !dark;
          mod[r][c] = dark ? 1 : -1;
        }
      }
    }

    return { size, mod };
  }

  function renderToCanvas(canvas, text, pixelSize = 180) {
    const { size, mod } = encode(text);
    const quiet = 3;
    const total = size + quiet * 2;
    const scale = Math.max(2, Math.floor(pixelSize / total));
    canvas.width = total * scale;
    canvas.height = total * scale;
    const ctx = canvas.getContext("2d");
    ctx.fillStyle = "#FFFFFF";
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.fillStyle = "#0F172A";
    for (let r = 0; r < size; r++) {
      for (let c = 0; c < size; c++) {
        if (mod[r][c] === 1) {
          ctx.fillRect((c + quiet) * scale, (r + quiet) * scale, scale, scale);
        }
      }
    }
  }

  return { encode, renderToCanvas };
})();
