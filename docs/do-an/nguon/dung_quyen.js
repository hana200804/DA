// Dựng quyển đồ án Signa (.docx) theo định dạng đồ án tốt nghiệp PTIT.
// Nội dung nằm trong noi-dung/*.md (cú pháp rút gọn, xem README.md cùng thư mục).
// Cách chạy: node dung_quyen.js <tệp ra.docx> [trang.json]
// trang.json (tuỳ chọn) chứa số trang của đề mục, hình, bảng do kiem_trang.py đo được.
const fs = require('fs');
const path = require('path');
const {
  Document, Packer, Paragraph, TextRun, ImageRun, Table, TableRow, TableCell, WidthType,
  AlignmentType, HeadingLevel, PageBreak, Footer, PageNumber, NumberFormat, BorderStyle,
  ShadingType, TabStopType, LevelFormat, PageBorderDisplay, PageBorderOffsetFrom,
  VerticalAlign, LineRuleType,
} = require('docx');

const DIR = __dirname;
const IMG = path.join(DIR, '..', 'hinh');
const OUT = process.argv[2] || path.join(DIR, '..', 'quyen-do-an.docx');
const PAGES = process.argv[3] && fs.existsSync(process.argv[3]) ? JSON.parse(fs.readFileSync(process.argv[3], 'utf8')) : {};
const INFO = JSON.parse(fs.readFileSync(path.join(DIR, 'thong-tin.json'), 'utf8'));

const FONT = 'Times New Roman';
const SIZE = 26; // 13 pt
const CM = 567; // DXA mỗi cm
const TEXT_W = 16 * CM; // A4 21 cm − lề trái 3 cm − lề phải 2 cm
const LINE = 240 * 1.3; // giãn dòng 1,3 (kiểu auto: 240 = 1 dòng)

// ---------- Inline: **đậm**, *nghiêng*, `mã` ----------
// Chỉ số dưới kiểu x_b hoặc Σ_{c ≠ c*} trong văn bản thường (không áp cho mã trong backtick).
function plain(text, base) {
  const out = [];
  const re = /(?<![\w.])([A-Za-zΣ])_(\{[^}]*\}|[A-Za-z0-9*]+)/g;
  let last = 0; let m;
  while ((m = re.exec(text))) {
    out.push(new TextRun({ text: text.slice(last, m.index) + m[1], ...base }));
    out.push(new TextRun({ text: m[2].replace(/^\{|\}$/g, ''), subScript: true, ...base }));
    last = m.index + m[0].length;
  }
  if (last < text.length || !out.length) out.push(new TextRun({ text: text.slice(last), ...base }));
  return out;
}

function runs(text, base = {}) {
  const out = [];
  const re = /(\*\*[^*]+\*\*|\*[^*]+\*|`[^`]+`)/g;
  let last = 0; let m;
  while ((m = re.exec(text))) {
    if (m.index > last) out.push(...plain(text.slice(last, m.index), base));
    const t = m[0];
    if (t.startsWith('**')) out.push(new TextRun({ text: t.slice(2, -2), bold: true, ...base }));
    else if (t.startsWith('`')) out.push(new TextRun({ text: t.slice(1, -1), font: 'Courier New', size: (base.size || SIZE) - 2, ...base, ...(base.font ? {} : {}) }));
    else out.push(new TextRun({ text: t.slice(1, -1), italics: true, ...base }));
    last = m.index + t.length;
  }
  if (last < text.length) out.push(...plain(text.slice(last), base));
  return out;
}

const para = (text, opt = {}) => new Paragraph({
  children: runs(text, opt.run || {}),
  alignment: opt.align || AlignmentType.JUSTIFIED,
  indent: opt.indent === undefined ? { firstLine: Math.round(1 * CM) } : opt.indent,
  spacing: { before: opt.before || 0, after: opt.after === undefined ? 120 : opt.after, line: opt.line || LINE, lineRule: LineRuleType.AUTO },
  keepNext: opt.keepNext, pageBreakBefore: opt.pageBreakBefore, style: opt.style,
});

// ---------- Đọc nội dung ----------
const files = fs.readdirSync(path.join(DIR, 'noi-dung')).filter((f) => f.endsWith('.md')).sort();
const blocks = [];
for (const f of files) {
  const lines = fs.readFileSync(path.join(DIR, 'noi-dung', f), 'utf8').split('\n');
  let i = 0;
  while (i < lines.length) {
    const l = lines[i];
    if (!l.trim() || l.startsWith('<!--')) { i++; continue; }
    if (l.startsWith('#! ')) { blocks.push({ k: 'h1', text: l.slice(3).trim(), unnumbered: true }); i++; continue; }
    if (l.startsWith('# ')) { blocks.push({ k: 'h1', text: l.slice(2).trim() }); i++; continue; }
    if (l.startsWith('## ')) { blocks.push({ k: 'h2', text: l.slice(3).trim() }); i++; continue; }
    if (l.startsWith('### ')) { blocks.push({ k: 'h3', text: l.slice(4).trim() }); i++; continue; }
    if (l.startsWith('!fig ')) {
      const [file, w, cap, id] = l.slice(5).split('|').map((s) => s.trim());
      blocks.push({ k: 'fig', file, w: parseFloat(w), cap, id }); i++; continue;
    }
    if (l.startsWith('!ph ')) { // khung chờ ảnh chụp màn hình
      const [h, cap, id] = l.slice(4).split('|').map((s) => s.trim());
      blocks.push({ k: 'ph', h: parseFloat(h), cap, id }); i++; continue;
    }
    if (l.startsWith('!tab ')) {
      const [id, cap, widths] = l.slice(5).split('|').map((s) => s.trim());
      const rows = []; i++;
      while (i < lines.length && lines[i].trim().startsWith('|')) {
        const cells = lines[i].trim().replace(/^\||\|$/g, '').split('|').map((s) => s.trim());
        if (!cells.every((c) => /^:?-+:?$/.test(c))) rows.push(cells);
        i++;
      }
      blocks.push({ k: 'tab', id, cap, widths: widths.split(',').map(Number), rows }); continue;
    }
    if (l.startsWith('$$ ')) { blocks.push({ k: 'eq', text: l.slice(3).trim() }); i++; continue; }
    if (l.startsWith('!ref ')) { blocks.push({ k: 'ref', text: l.slice(5).trim() }); i++; continue; }
    if (l.startsWith('!pagebreak')) { blocks.push({ k: 'pb' }); i++; continue; }
    if (/^- /.test(l)) {
      const items = [];
      while (i < lines.length && /^( {2})?- /.test(lines[i])) {
        const lvl = lines[i].startsWith('  ') ? 1 : 0;
        items.push({ lvl, text: lines[i].replace(/^ *- /, '') }); i++;
      }
      blocks.push({ k: 'ul', items }); continue;
    }
    if (/^\d+\. /.test(l)) {
      const items = [];
      while (i < lines.length && /^\d+\. /.test(lines[i])) { items.push(lines[i].replace(/^\d+\. /, '')); i++; }
      blocks.push({ k: 'ol', items }); continue;
    }
    // đoạn văn: gộp các dòng liền nhau
    let text = l.trim(); i++;
    while (i < lines.length && lines[i].trim() && !/^(#|!|\$\$ |- |\d+\. |\|)/.test(lines[i])) { text += ' ' + lines[i].trim(); i++; }
    blocks.push({ k: 'p', text });
  }
}

// ---------- Đánh số chương, hình, bảng ----------
let chap = 0; let nFig = 0; let nTab = 0; let nOl = 0; let prefix = '';
const refs = {}; const figList = []; const tabList = []; const toc = [];
for (const b of blocks) {
  if (b.k === 'h1') {
    nFig = 0; nTab = 0;
    const tag = b.text.match(/\s*\{([^}]*)\}$/);
    if (tag) b.text = b.text.slice(0, tag.index);
    if (!b.unnumbered) { chap++; prefix = `${chap}.`; b.label = `CHƯƠNG ${chap}. ${b.text.toUpperCase()}`; } else { prefix = tag ? `${tag[1]}.` : ''; b.label = b.text.toUpperCase(); }
    b.chap = b.unnumbered ? null : chap; toc.push({ lvl: 1, text: b.label });
  } else if (b.k === 'h2' || b.k === 'h3') {
    toc.push({ lvl: b.k === 'h2' ? 2 : 3, text: b.text }); b.label = b.text;
  } else if (b.k === 'fig' || b.k === 'ph') {
    nFig++; b.num = `${prefix}${nFig}`; if (b.id) refs['fig:' + b.id] = `Hình ${b.num}`;
    figList.push({ text: `Hình ${b.num}. ${b.cap}` });
  } else if (b.k === 'tab') {
    nTab++; b.num = `${prefix}${nTab}`; if (b.id) refs['tab:' + b.id] = `Bảng ${b.num}`;
    tabList.push({ text: `Bảng ${b.num}. ${b.cap}` });
  }
}
const resolve = (t) => t.replace(/@(fig|tab):([\w-]+)/g, (m, a, id) => {
  if (!refs[`${a}:${id}`]) throw new Error('Thiếu tham chiếu ' + m);
  return refs[`${a}:${id}`];
});

// ---------- Thành phần ----------
const border = { style: BorderStyle.SINGLE, size: 4, color: '000000' };
const cellBorders = { top: border, bottom: border, left: border, right: border };

function caption(text, before = 60, after = 200) {
  return new Paragraph({
    children: runs(text, { italics: false }), alignment: AlignmentType.CENTER,
    spacing: { before, after, line: 300, lineRule: LineRuleType.AUTO }, keepNext: false,
  });
}
function capRuns(prefix, cap) {
  return [new TextRun({ text: prefix + '. ', bold: true }), ...runs(cap, { italics: true })];
}

function table(b) {
  const total = b.widths.reduce((a, c) => a + c, 0);
  const widths = b.widths.map((w) => Math.round((w / total) * TEXT_W));
  const fix = TEXT_W - widths.reduce((a, c) => a + c, 0); widths[widths.length - 1] += fix;
  const rows = b.rows.map((r, ri) => new TableRow({
    tableHeader: ri === 0, cantSplit: true,
    children: widths.map((w, ci) => new TableCell({
      width: { size: w, type: WidthType.DXA }, borders: cellBorders,
      shading: ri === 0 ? { type: ShadingType.CLEAR, fill: 'D9D9D9', color: 'auto' } : undefined,
      margins: { top: 40, bottom: 40, left: 90, right: 90 }, verticalAlign: VerticalAlign.CENTER,
      children: (r[ci] || '').split('<br>').map((t) => new Paragraph({
        children: runs(resolve(t), { size: 24, bold: ri === 0 ? true : undefined }),
        alignment: ri === 0 ? AlignmentType.CENTER : AlignmentType.LEFT,
        spacing: { before: 0, after: 0, line: 276, lineRule: LineRuleType.AUTO },
      })),
    })),
  }));
  return [
    new Paragraph({ children: capRuns(`Bảng ${b.num}`, b.cap), alignment: AlignmentType.CENTER, keepNext: true, spacing: { before: 120, after: 80, line: 300, lineRule: LineRuleType.AUTO } }),
    new Table({ width: { size: TEXT_W, type: WidthType.DXA }, columnWidths: widths, rows }),
    new Paragraph({ children: [], spacing: { before: 0, after: 120 } }),
  ];
}

function figure(b) {
  const file = path.join(IMG, b.file);
  const buf = fs.readFileSync(file);
  const w = buf.readUInt32BE(16); const h = buf.readUInt32BE(20); // PNG IHDR
  const maxW = (b.w || 16) * 37.8; const maxH = 21 * 37.8; // px ở 96 dpi
  let tw = maxW; let th = (h / w) * tw;
  if (th > maxH) { th = maxH; tw = (w / h) * th; }
  return [
    new Paragraph({ children: [new ImageRun({ type: 'png', data: buf, transformation: { width: Math.round(tw), height: Math.round(th) } })], alignment: AlignmentType.CENTER, keepNext: true, spacing: { before: 120, after: 0 } }),
    new Paragraph({ children: capRuns(`Hình ${b.num}`, b.cap), alignment: AlignmentType.CENTER, spacing: { before: 80, after: 200, line: 300, lineRule: LineRuleType.AUTO } }),
  ];
}

function placeholder(b) {
  const hCm = b.h || 8;
  return [
    new Table({
      width: { size: 12 * CM, type: WidthType.DXA }, columnWidths: [12 * CM], alignment: AlignmentType.CENTER,
      rows: [new TableRow({ height: { value: hCm * CM, rule: 'exact' }, children: [new TableCell({
        width: { size: 12 * CM, type: WidthType.DXA }, verticalAlign: VerticalAlign.CENTER,
        borders: { top: { style: BorderStyle.DASHED, size: 6, color: '808080' }, bottom: { style: BorderStyle.DASHED, size: 6, color: '808080' }, left: { style: BorderStyle.DASHED, size: 6, color: '808080' }, right: { style: BorderStyle.DASHED, size: 6, color: '808080' } },
        children: [new Paragraph({ alignment: AlignmentType.CENTER, children: [new TextRun({ text: `[Chèn ảnh chụp màn hình: ${b.cap}]`, italics: true, color: '808080', size: 24 })] })],
      })] })],
    }),
    new Paragraph({ children: capRuns(`Hình ${b.num}`, b.cap), alignment: AlignmentType.CENTER, spacing: { before: 80, after: 200, line: 300, lineRule: LineRuleType.AUTO } }),
  ];
}

function headingPara(b) {
  if (b.k === 'h1') {
    return new Paragraph({ heading: HeadingLevel.HEADING_1, children: [new TextRun({ text: b.label })], pageBreakBefore: true, alignment: AlignmentType.CENTER });
  }
  return new Paragraph({ heading: b.k === 'h2' ? HeadingLevel.HEADING_2 : HeadingLevel.HEADING_3, children: [new TextRun({ text: b.label })] });
}

function body() {
  const out = [];
  for (const b of blocks) {
    if (b.k === 'h1' || b.k === 'h2' || b.k === 'h3') out.push(headingPara(b));
    else if (b.k === 'p') out.push(para(resolve(b.text)));
    else if (b.k === 'eq') out.push(para(b.text, { align: AlignmentType.CENTER, indent: { firstLine: 0 }, run: { italics: true } }));
    else if (b.k === 'ul') b.items.forEach((it) => out.push(new Paragraph({ children: runs(resolve(it.text)), numbering: { reference: 'gach', level: it.lvl }, alignment: AlignmentType.JUSTIFIED, spacing: { after: 60, line: LINE, lineRule: LineRuleType.AUTO } })));
    else if (b.k === 'ol') { nOl++; b.items.forEach((it) => out.push(new Paragraph({ children: runs(resolve(it)), numbering: { reference: 'so', level: 0, instance: nOl }, alignment: AlignmentType.JUSTIFIED, spacing: { after: 60, line: LINE, lineRule: LineRuleType.AUTO } }))); }
    else if (b.k === 'tab') out.push(...table(b));
    else if (b.k === 'fig') out.push(...figure(b));
    else if (b.k === 'ph') out.push(...placeholder(b));
    else if (b.k === 'ref') out.push(para(b.text, { align: AlignmentType.LEFT, indent: { left: 567, hanging: 567 } }));
    else if (b.k === 'pb') out.push(new Paragraph({ children: [new PageBreak()] }));
  }
  return out;
}

// ---------- Phần đầu ----------
const center = (text, o = {}) => new Paragraph({ alignment: AlignmentType.CENTER, spacing: { before: o.before || 0, after: o.after || 0, line: o.line || 300, lineRule: LineRuleType.AUTO }, children: [new TextRun({ text, bold: o.bold, size: o.size || SIZE, italics: o.italics })] });

function cover() {
  const kv = (k, v) => new TableRow({ children: [
    new TableCell({ width: { size: 6 * CM, type: WidthType.DXA }, borders: noB, children: [new Paragraph({ children: [new TextRun({ text: k, size: 28 })], spacing: { after: 60 } })] }),
    new TableCell({ width: { size: 8.5 * CM, type: WidthType.DXA }, borders: noB, children: v.map((x) => new Paragraph({ children: [new TextRun({ text: x, size: 28, bold: true })], spacing: { after: 60 } })) }),
  ] });
  const noB = { top: { style: BorderStyle.NONE, size: 0, color: 'FFFFFF' }, bottom: { style: BorderStyle.NONE, size: 0, color: 'FFFFFF' }, left: { style: BorderStyle.NONE, size: 0, color: 'FFFFFF' }, right: { style: BorderStyle.NONE, size: 0, color: 'FFFFFF' } };
  return [
    center('HỌC VIỆN CÔNG NGHỆ BƯU CHÍNH VIỄN THÔNG', { bold: true, size: 28, before: 200 }),
    center(INFO.khoa.toUpperCase(), { bold: true, size: 28, before: 60 }),
    center('──────── *** ────────', { before: 60, after: 500 }),
    center('[Chèn logo Học viện]', { italics: true, size: 24, after: 700 }),
    center('ĐỒ ÁN TỐT NGHIỆP ĐẠI HỌC', { bold: true, size: 36, after: 500 }),
    center('Đề tài:', { size: 28, after: 120, italics: true }),
    center(INFO.deTai.toUpperCase(), { bold: true, size: 32, after: 900, line: 360, lineRule: LineRuleType.AUTO }),
    new Table({ width: { size: 14.5 * CM, type: WidthType.DXA }, columnWidths: [6 * CM, 8.5 * CM], alignment: AlignmentType.CENTER, borders: { top: noB.top, bottom: noB.bottom, left: noB.left, right: noB.right, insideHorizontal: noB.top, insideVertical: noB.top },
      rows: [
        kv('Giảng viên hướng dẫn:', [INFO.gvhd]),
        kv('Sinh viên thực hiện:', INFO.sinhVien.map((s) => s.ten)),
        kv('Mã sinh viên:', INFO.sinhVien.map((s) => s.msv)),
        kv('Lớp:', [INFO.lop]),
        kv('Khoá:', [INFO.khoaHoc]),
        kv('Hệ:', [INFO.he]),
      ] }),
    center(`Hà Nội, ${INFO.thoiGian}`, { bold: true, size: 28, before: 900 }),
  ];
}

function frontHeading(text, pageBreak = true) {
  return new Paragraph({ heading: HeadingLevel.HEADING_1, children: [new TextRun({ text })], pageBreakBefore: pageBreak, alignment: AlignmentType.CENTER });
}
function dotted(n) {
  return Array.from({ length: n }, () => new Paragraph({ tabStops: [{ type: TabStopType.RIGHT, position: TEXT_W, leader: 'dot' }], children: [new TextRun('\t')], spacing: { line: 360, lineRule: LineRuleType.AUTO } }));
}

function nhanXet(title) {
  return [
    frontHeading(title),
    ...dotted(24),
    new Paragraph({ alignment: AlignmentType.RIGHT, spacing: { before: 240 }, children: [new TextRun({ text: 'Hà Nội, ngày …… tháng …… năm 20……', italics: true })] }),
    new Paragraph({ alignment: AlignmentType.RIGHT, spacing: { before: 60 }, indent: { right: 1 * CM }, children: [new TextRun({ text: title.includes('HƯỚNG DẪN') ? 'Giảng viên hướng dẫn' : 'Giảng viên phản biện', bold: true })] }),
    new Paragraph({ alignment: AlignmentType.RIGHT, indent: { right: 0.6 * CM }, children: [new TextRun({ text: '(Ký và ghi rõ họ tên)', italics: true })] }),
  ];
}

const FRONT = JSON.parse(fs.readFileSync(path.join(DIR, 'phan-dau.json'), 'utf8'));

function tocLine(text, lvl, page) {
  return new Paragraph({
    tabStops: [{ type: TabStopType.RIGHT, position: TEXT_W, leader: 'dot' }],
    indent: { left: (lvl - 1) * 0.6 * CM }, spacing: { before: lvl === 1 ? 100 : 0, after: 30, line: 300, lineRule: LineRuleType.AUTO },
    children: [new TextRun({ text, bold: lvl === 1 }), new TextRun({ text: `\t${page ?? ''}`, bold: lvl === 1 })],
  });
}

function front() {
  const out = [];
  out.push(...nhanXet('NHẬN XÉT, ĐÁNH GIÁ CỦA GIẢNG VIÊN HƯỚNG DẪN'));
  out.push(...nhanXet('NHẬN XÉT, ĐÁNH GIÁ CỦA GIẢNG VIÊN PHẢN BIỆN'));
  for (const sec of FRONT.sections) {
    out.push(frontHeading(sec.title));
    sec.paras.forEach((t) => out.push(para(t)));
    if (sec.sign) {
      out.push(new Paragraph({ alignment: AlignmentType.RIGHT, spacing: { before: 240 }, children: [new TextRun({ text: sec.sign[0], italics: true })] }));
      sec.sign.slice(1).forEach((s) => out.push(new Paragraph({ alignment: AlignmentType.RIGHT, indent: { right: 1 * CM }, children: [new TextRun({ text: s, bold: true })] })));
    }
  }
  out.push(frontHeading('MỤC LỤC'));
  toc.forEach((t) => out.push(tocLine(t.text, t.lvl, PAGES[`h:${t.text}`])));
  out.push(frontHeading('DANH MỤC HÌNH VẼ'));
  figList.forEach((t) => out.push(tocLine(t.text, 2, PAGES[`c:${t.text.split('.').slice(0, 2).join('.')}`])));
  out.push(frontHeading('DANH MỤC BẢNG BIỂU'));
  tabList.forEach((t) => out.push(tocLine(t.text, 2, PAGES[`c:${t.text.split('.').slice(0, 2).join('.')}`])));
  out.push(frontHeading('DANH MỤC CÁC TỪ VIẾT TẮT VÀ THUẬT NGỮ'));
  out.push(...table({ num: '', cap: '', widths: [3, 6.5, 6.5], rows: [['Từ viết tắt', 'Tiếng Anh', 'Nghĩa tiếng Việt'], ...FRONT.abbr] }).slice(1));
  return out;
}

// ---------- Tài liệu ----------
const footer = new Footer({ children: [new Paragraph({ alignment: AlignmentType.CENTER, children: [new TextRun({ children: [PageNumber.CURRENT], size: 24 })] })] });
const margin = { top: Math.round(2.5 * CM), bottom: Math.round(2.5 * CM), left: 3 * CM, right: 2 * CM, footer: Math.round(1.2 * CM) };
const pageBorder = { style: BorderStyle.DOUBLE, size: 12, color: '000000', space: 24 };

const doc = new Document({
  creator: 'Nhóm Signa', title: INFO.deTai, description: 'Quyển đồ án tốt nghiệp',
  styles: {
    default: { document: { run: { font: FONT, size: SIZE }, paragraph: { spacing: { line: LINE, lineRule: LineRuleType.AUTO } } } },
    paragraphStyles: [
      { id: 'Heading1', name: 'Heading 1', basedOn: 'Normal', next: 'Normal', quickFormat: true, run: { font: FONT, size: 28, bold: true, color: '000000' }, paragraph: { spacing: { before: 0, after: 360, line: 360, lineRule: LineRuleType.AUTO }, alignment: AlignmentType.CENTER, keepNext: true, outlineLevel: 0 } },
      { id: 'Heading2', name: 'Heading 2', basedOn: 'Normal', next: 'Normal', quickFormat: true, run: { font: FONT, size: 26, bold: true, color: '000000' }, paragraph: { spacing: { before: 240, after: 120, line: 320, lineRule: LineRuleType.AUTO }, keepNext: true, outlineLevel: 1 } },
      { id: 'Heading3', name: 'Heading 3', basedOn: 'Normal', next: 'Normal', quickFormat: true, run: { font: FONT, size: 26, bold: true, italics: true, color: '000000' }, paragraph: { spacing: { before: 180, after: 100, line: 320, lineRule: LineRuleType.AUTO }, keepNext: true, outlineLevel: 2 } },
    ],
  },
  numbering: { config: [
    { reference: 'gach', levels: [
      { level: 0, format: LevelFormat.BULLET, text: '–', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: Math.round(1.2 * CM), hanging: Math.round(0.5 * CM) } } } },
      { level: 1, format: LevelFormat.BULLET, text: '+', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: Math.round(1.9 * CM), hanging: Math.round(0.5 * CM) } } } },
    ] },
    { reference: 'so', levels: [
      { level: 0, format: LevelFormat.DECIMAL, text: '%1)', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: Math.round(1.2 * CM), hanging: Math.round(0.6 * CM) } } } },
    ] },
  ] },
  sections: [
    { properties: { page: { size: { width: 21 * CM, height: Math.round(29.7 * CM) }, margin: { top: 2 * CM, bottom: 2 * CM, left: Math.round(2.5 * CM), right: 2 * CM },
      borders: { pageBorderTop: pageBorder, pageBorderBottom: pageBorder, pageBorderLeft: pageBorder, pageBorderRight: pageBorder, pageBorders: { display: PageBorderDisplay.ALL_PAGES, offsetFrom: PageBorderOffsetFrom.TEXT } } } },
      children: cover() },
    { properties: { page: { size: { width: 21 * CM, height: Math.round(29.7 * CM) }, margin, pageNumbers: { start: 1, formatType: NumberFormat.LOWER_ROMAN } } },
      footers: { default: footer }, children: front() },
    { properties: { page: { size: { width: 21 * CM, height: Math.round(29.7 * CM) }, margin, pageNumbers: { start: 1, formatType: NumberFormat.DECIMAL } } },
      footers: { default: footer }, children: body() },
  ],
});

Packer.toBuffer(doc).then((buf) => {
  fs.writeFileSync(OUT, buf);
  fs.writeFileSync(path.join(DIR, '.muc-luc.json'), JSON.stringify({ toc, figList, tabList }, null, 1));
  console.log('Đã ghi', OUT, '| đề mục', toc.length, '| hình', figList.length, '| bảng', tabList.length);
});
