/**
 * BẢNG CHẤM CÔNG — TỰ ĐỘNG ĐỒNG BỘ GOOGLE SHEETS & CHIA SẺ ZALO CHỈ XEM (v6)
 * Tác giả ứng dụng: Trần Phạm Thành
 *
 * Hướng dẫn triển khai:
 * 1. Mở Google Sheet của bạn -> Tiện ích mở rộng (Extensions) -> Apps Script.
 * 2. Xóa toàn bộ mã cũ, dán toàn bộ đoạn mã này vào rồi nhấn Lưu (Ctrl + S).
 * 3. Nhấn "Triển khai" (Deploy) -> "Tùy chọn triển khai mới" (New deployment).
 *    (Nếu đã triển khai bản cũ, vào "Quản lý các tùy chọn triển khai" -> chọn biểu tượng Bút chì -> Phiên bản mới -> Triển khai để giữ nguyên link cũ).
 * 4. Chọn loại: "Ứng dụng web" (Web app).
 *    - Thực thi dưới dạng (Execute as): Tôi (Me)
 *    - Người có quyền truy cập (Who has access): Bất kỳ ai (Anyone)
 * 5. Nhấn Triển khai -> Cấp quyền -> Copy đường link Web App (/exec) dán vào app Bảng Chấm Công.
 */

const BACKUP_SHEET_NAME = '_BACKUP_APP_DATA';
const SUMMARY_SHEET_NAME = 'TONG_HOP_DU_AN';
const DAYS_ORDER = [
  { key: 'cn', label: 'CN' },
  { key: 't2', label: 'THỨ 2' },
  { key: 't3', label: 'THỨ 3' },
  { key: 't4', label: 'THỨ 4' },
  { key: 't5', label: 'THỨ 5' },
  { key: 't6', label: 'THỨ 6' },
  { key: 't7', label: 'THỨ 7' }
];

function sanitizeSheetName(name) {
  let clean = String(name || 'Sheet')
    .replace(/[\[\]\*\/\\\?\:]/g, '-')
    .replace(/\s+/g, ' ')
    .trim();
  if (clean.length > 95) clean = clean.substring(0, 95);
  return clean || 'BangChamCong';
}

function getOrCreateSheet(ss, name) {
  let sheet = ss.getSheetByName(name);
  if (!sheet) {
    sheet = ss.insertSheet(name);
  }
  return sheet;
}

function calcDayCong(cell, hpd, mult) {
  const base = Number(cell && cell.base) || 0;
  const ot = Number(cell && cell.ot) || 0;
  return base + (ot / hpd) * mult;
}

function formatDayDisplay(cell) {
  const base = Number(cell && cell.base) || 0;
  const ot = Number(cell && cell.ot) || 0;
  if (base > 0 && ot > 0) return base + ' (+' + ot + 'h)';
  if (base > 0) return base;
  if (ot > 0) return ot + ' tiếng';
  return '';
}

function formatNowVN() {
  return Utilities.formatDate(new Date(), Session.getScriptTimeZone() || 'Asia/Ho_Chi_Minh', 'HH:mm:ss dd/MM/yyyy');
}

function writeWeekSheet(ss, tabName, proj, week, settings, author) {
  const hpd = Number(settings && settings.hoursPerDay) || 8;
  const mult = Number(settings && settings.otMultiplier) || 1;
  const sheet = getOrCreateSheet(ss, tabName);
  sheet.clear();

  sheet.getRange('A1:N1').merge()
    .setValue('BẢNG CHẤM CÔNG ' + String(week.name || '').toUpperCase())
    .setFontSize(16).setFontWeight('bold').setFontColor('#b71c1c')
    .setHorizontalAlignment('center').setVerticalAlignment('middle');
  sheet.setRowHeight(1, 34);

  sheet.getRange('A2:J2').merge()
    .setValue('DỰ ÁN: ' + String(proj.name || '').toUpperCase() + (proj.note ? ' — ' + proj.note : ''))
    .setFontSize(11).setFontWeight('bold').setFontColor('#111827');

  sheet.getRange('K2:N2').merge()
    .setValue('1 ngày = ' + hpd + ' tiếng | Hệ số TC: ' + mult + 'x | Tác giả: ' + (author || 'Trần Phạm Thành'))
    .setFontSize(9).setFontColor('#4b5563').setHorizontalAlignment('right');

  sheet.getRange('A4:A5').merge().setValue('STT');
  sheet.getRange('B4:B5').merge().setValue('HỌ TÊN');
  sheet.getRange('C4:C5').merge().setValue('Thợ/phụ');
  sheet.getRange('D4:J4').merge().setValue('THỨ / NGÀY');
  for (let i = 0; i < DAYS_ORDER.length; i++) {
    sheet.getRange(5, 4 + i).setValue(DAYS_ORDER[i].label);
  }
  sheet.getRange('K4:K5').merge().setValue('TĂNG CA\n(GIỜ)');
  sheet.getRange('L4:L5').merge().setValue('TỔNG\nCÔNG');
  sheet.getRange('M4:M5').merge().setValue('LƯƠNG/NGÀY');
  sheet.getRange('N4:N5').merge().setValue('TỔNG LƯƠNG');

  sheet.getRange('A4:N5')
    .setBackground('#fce5cd')
    .setFontWeight('bold')
    .setFontColor('#111827')
    .setHorizontalAlignment('center')
    .setVerticalAlignment('middle')
    .setWrap(true)
    .setBorder(true, true, true, true, true, true, '#333333', SpreadsheetApp.BorderStyle.SOLID);

  const workers = Array.isArray(week.workers) ? week.workers : [];
  const startRow = 6;
  let sumOT = 0;
  let sumCong = 0;
  let sumSalary = 0;
  let anyWage = false;

  const rowsData = [];
  for (let idx = 0; idx < workers.length; idx++) {
    const w = workers[idx];
    let wCong = 0;
    let wOT = 0;
    const dayVals = [];
    for (let d = 0; d < DAYS_ORDER.length; d++) {
      const cell = (w.days && w.days[DAYS_ORDER[d].key]) || { base: 0, ot: 0 };
      wOT += Number(cell.ot) || 0;
      wCong += calcDayCong(cell, hpd, mult);
      dayVals.push(formatDayDisplay(cell));
    }
    const wageNum = (w.wage !== '' && w.wage !== null && w.wage !== undefined && Number(w.wage) > 0) ? Number(w.wage) : '';
    const salaryNum = (wageNum !== '' && wCong > 0) ? Math.round(wCong * wageNum) : '';

    sumOT += wOT;
    sumCong += wCong;
    if (wageNum !== '') {
      anyWage = true;
      sumSalary += (wCong * wageNum);
    }

    rowsData.push([
      idx + 1,
      w.name || '',
      w.role || '',
      ...dayVals,
      wOT > 0 ? Math.round(wOT * 1000) / 1000 : '',
      wCong > 0 ? Math.round(wCong * 1000) / 1000 : '',
      wageNum,
      salaryNum
    ]);
  }

  if (rowsData.length > 0) {
    const dataRange = sheet.getRange(startRow, 1, rowsData.length, 14);
    dataRange.setValues(rowsData)
      .setVerticalAlignment('middle')
      .setBorder(true, true, true, true, true, true, '#666666', SpreadsheetApp.BorderStyle.SOLID);

    sheet.getRange(startRow, 1, rowsData.length, 1).setHorizontalAlignment('center');
    sheet.getRange(startRow, 2, rowsData.length, 1).setHorizontalAlignment('left').setFontWeight('bold');
    sheet.getRange(startRow, 3, rowsData.length, 10).setHorizontalAlignment('center');
    sheet.getRange(startRow, 13, rowsData.length, 2)
      .setHorizontalAlignment('right')
      .setNumberFormat('#,##0 "đ"');
    sheet.getRange(startRow, 14, rowsData.length, 1).setFontWeight('bold').setFontColor('#b71c1c');
  }

  const totalRow = startRow + Math.max(rowsData.length, 1) + 1;
  sheet.getRange(totalRow, 1, 1, 10).merge()
    .setValue('TỔNG CỘNG TUẦN')
    .setHorizontalAlignment('right')
    .setFontWeight('bold')
    .setFontColor('#b71c1c');

  sheet.getRange(totalRow, 11).setValue(sumOT > 0 ? Math.round(sumOT * 1000) / 1000 : '').setHorizontalAlignment('center').setFontWeight('bold').setFontColor('#1d4ed8');
  sheet.getRange(totalRow, 12).setValue(sumCong > 0 ? Math.round(sumCong * 1000) / 1000 : '').setHorizontalAlignment('center').setFontWeight('bold');
  sheet.getRange(totalRow, 14)
    .setValue((anyWage && sumSalary > 0) ? Math.round(sumSalary) : '')
    .setHorizontalAlignment('right')
    .setNumberFormat('#,##0 "đ"')
    .setFontWeight('bold')
    .setFontColor('#b71c1c');

  sheet.getRange(totalRow, 1, 1, 14)
    .setBackground('#fff7ed')
    .setBorder(true, true, true, true, true, true, '#333333', SpreadsheetApp.BorderStyle.SOLID);

  sheet.getRange(totalRow + 2, 1, 1, 14).merge()
    .setValue('Đồng bộ tự động từ App Bảng Chấm Công lúc: ' + formatNowVN())
    .setFontSize(9).setFontStyle('italic').setFontColor('#6b7280');

  sheet.setColumnWidth(1, 45);
  sheet.setColumnWidth(2, 170);
  sheet.setColumnWidth(3, 75);
  for (let c = 4; c <= 10; c++) sheet.setColumnWidth(c, 80);
  sheet.setColumnWidth(11, 88);
  sheet.setColumnWidth(12, 85);
  sheet.setColumnWidth(13, 120);
  sheet.setColumnWidth(14, 135);

  return { sumOT, sumCong, sumSalary: anyWage ? sumSalary : 0 };
}

function writeSummarySheet(ss, summaryRows, author) {
  const sheet = getOrCreateSheet(ss, SUMMARY_SHEET_NAME);
  sheet.clear();

  sheet.getRange('A1:G1').merge()
    .setValue('TỔNG HỢP BẢNG CHẤM CÔNG CÁC DỰ ÁN CÔNG TRÌNH')
    .setFontSize(15).setFontWeight('bold').setFontColor('#b71c1c')
    .setHorizontalAlignment('center').setVerticalAlignment('middle');
  sheet.setRowHeight(1, 34);

  sheet.getRange('A2:G2').merge()
    .setValue('Tác giả app: ' + (author || 'Trần Phạm Thành') + ' | Cập nhật lần cuối: ' + formatNowVN())
    .setFontSize(10).setFontColor('#4b5563').setHorizontalAlignment('center');

  const headers = [['STT', 'DỰ ÁN CÔNG TRÌNH', 'GHI CHÚ', 'SỐ TUẦN', 'TỔNG TĂNG CA (GIỜ)', 'TỔNG CÔNG', 'TỔNG LƯƠNG']];
  sheet.getRange('A4:G4').setValues(headers)
    .setBackground('#fce5cd').setFontWeight('bold')
    .setHorizontalAlignment('center').setVerticalAlignment('middle')
    .setBorder(true, true, true, true, true, true, '#333333', SpreadsheetApp.BorderStyle.SOLID);

  if (summaryRows.length > 0) {
    sheet.getRange(5, 1, summaryRows.length, 7).setValues(summaryRows)
      .setVerticalAlignment('middle')
      .setBorder(true, true, true, true, true, true, '#666666', SpreadsheetApp.BorderStyle.SOLID);
    sheet.getRange(5, 1, summaryRows.length, 1).setHorizontalAlignment('center');
    sheet.getRange(5, 2, summaryRows.length, 1).setFontWeight('bold');
    sheet.getRange(5, 4, summaryRows.length, 3).setHorizontalAlignment('center');
    sheet.getRange(5, 7, summaryRows.length, 1).setHorizontalAlignment('right').setNumberFormat('#,##0 "đ"').setFontWeight('bold').setFontColor('#b71c1c');
  }

  sheet.setColumnWidth(1, 50);
  sheet.setColumnWidth(2, 220);
  sheet.setColumnWidth(3, 220);
  sheet.setColumnWidth(4, 85);
  sheet.setColumnWidth(5, 140);
  sheet.setColumnWidth(6, 100);
  sheet.setColumnWidth(7, 145);

  ss.setActiveSheet(sheet);
  ss.moveActiveSheet(1);
}

function saveBackupJson(ss, rawJson, updatedAtStr) {
  const sheet = getOrCreateSheet(ss, BACKUP_SHEET_NAME);
  sheet.clear();
  const chunkSize = 40000;
  const rows = [];
  for (let i = 0; i < rawJson.length; i += chunkSize) {
    rows.push([rawJson.substring(i, i + chunkSize)]);
  }
  if (rows.length > 0) {
    sheet.getRange(1, 1, rows.length, 1).setValues(rows);
  }
  sheet.getRange('B1').setValue(updatedAtStr || formatNowVN());
  if (!sheet.isSheetHidden()) {
    sheet.hideSheet();
  }
}

function readBackupPayload(ss) {
  const sheet = ss.getSheetByName(BACKUP_SHEET_NAME);
  if (!sheet) return null;
  const lastRow = sheet.getLastRow();
  if (lastRow < 1) return null;
  const vals = sheet.getRange(1, 1, lastRow, 1).getValues();
  const raw = vals.map(r => r[0]).join('');
  if (!raw) return null;
  const updatedAt = String(sheet.getRange('B1').getValue() || '');
  return { data: JSON.parse(raw), updatedAt };
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}

function doGet(e) {
  try {
    const params = (e && e.parameter) || {};
    const action = params.action || 'ping';
    const ss = SpreadsheetApp.getActiveSpreadsheet();

    // Read-only live view endpoint (used by Zalo shared link)
    if (action === 'view') {
      const backup = readBackupPayload(ss);
      if (!backup || !backup.data) {
        return jsonResponse({ status: 'empty', message: 'Ứng dụng chủ chưa đồng bộ dữ liệu lên Google Sheet.' });
      }
      const dataCopy = backup.data;
      const projectId = params.projectId || '';
      if (projectId && Array.isArray(dataCopy.projects)) {
        const matched = dataCopy.projects.filter(p => p.id === projectId);
        if (matched.length > 0) {
          dataCopy.projects = matched;
        }
      }
      return jsonResponse({
        status: 'ok',
        readOnly: true,
        data: dataCopy,
        updatedAt: backup.updatedAt,
        sheetName: ss.getName()
      });
    }

    if (action === 'restore') {
      const backup = readBackupPayload(ss);
      if (!backup || !backup.data) {
        return jsonResponse({ status: 'empty', message: 'Chưa có dữ liệu sao lưu trên Google Sheet.' });
      }
      return jsonResponse({
        status: 'ok',
        data: backup.data,
        updatedAt: backup.updatedAt,
        sheetName: ss.getName()
      });
    }

    return jsonResponse({
      status: 'ok',
      message: 'Kết nối Google Sheet thành công!',
      sheetName: ss.getName(),
      sheetUrl: ss.getUrl()
    });
  } catch (err) {
    return jsonResponse({ status: 'error', message: String(err) });
  }
}

function doPost(e) {
  try {
    const rawBody = e && e.postData && e.postData.contents ? e.postData.contents : '{}';
    const payload = JSON.parse(rawBody);
    const data = payload.data || payload;
    const author = payload.author || 'Trần Phạm Thành';
    const ss = SpreadsheetApp.getActiveSpreadsheet();

    const projects = Array.isArray(data.projects) ? data.projects : [];
    const settings = data.settings || { hoursPerDay: 8, otMultiplier: 1 };

    const summaryRows = [];
    let syncedTabs = 0;

    for (let p = 0; p < projects.length; p++) {
      const proj = projects[p];
      const weeks = Array.isArray(proj.weeks) ? proj.weeks : [];
      let pOT = 0, pCong = 0, pSalary = 0;

      for (let w = 0; w < weeks.length; w++) {
        const week = weeks[w];
        const tabName = sanitizeSheetName((proj.name || ('DuAn' + (p + 1))) + ' - ' + (week.name || ('Tuan ' + (w + 1))));
        const res = writeWeekSheet(ss, tabName, proj, week, settings, author);
        pOT += res.sumOT;
        pCong += res.sumCong;
        pSalary += res.sumSalary;
        syncedTabs++;
      }

      summaryRows.push([
        p + 1,
        proj.name || '',
        proj.note || '',
        weeks.length,
        pOT > 0 ? Math.round(pOT * 1000) / 1000 : '',
        pCong > 0 ? Math.round(pCong * 1000) / 1000 : '',
        pSalary > 0 ? Math.round(pSalary) : ''
      ]);
    }

    const updatedAtStr = formatNowVN();
    writeSummarySheet(ss, summaryRows, author);
    saveBackupJson(ss, JSON.stringify(data), updatedAtStr);

    return jsonResponse({
      status: 'ok',
      message: 'Đã lưu ' + syncedTabs + ' bảng tuần lên Google Sheet!',
      sheetName: ss.getName(),
      sheetUrl: ss.getUrl(),
      updatedAt: updatedAtStr
    });
  } catch (err) {
    return jsonResponse({ status: 'error', message: String(err) });
  }
}
