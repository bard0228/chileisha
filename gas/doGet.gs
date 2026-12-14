/**
 * 吃了啥 Live Sync & Mobile Capture API（GAS Web App v2.3）
 *
 * 【部署方式】
 * 1. 貼到原本的 Apps Script 專案，取代舊程式碼。
 * 2. 左側「專案設定（齒輪）」→「指令碼屬性」→ 新增屬性：
 *    - 屬性名稱：CHILEISHA_SECRET
 *    - 值：自訂一組密碼（需與手機 App 後台設定的 GAS Secret 一致）
 * 3. 在編輯器上方函式選單選 `authorize` → 點「執行」，完成 Google 試算表與 Drive 權限授權。
 * 4. 「部署 > 管理部署作業 > 編輯 > 版本：新版本 > 部署」（網址不變）。
 */

var SHEET_ID = '1J-x0j28NAYFO6hp1FGoy5IMOX3Vlg6XmA89voImYk14';
var DRIVE_FOLDER_ID = '1CoU1vEjEBoXvvcp6CrIpDbzuai-CSaJ4';

function authorize() {
  SpreadsheetApp.openById(SHEET_ID).getName();
  var folder = DriveApp.getFolderById(DRIVE_FOLDER_ID);
  var probe = folder.createFile(Utilities.newBlob('ok', 'text/plain', '.auth_probe'));
  probe.setTrashed(true);
  Logger.log('試算表與 Drive 寫入授權完成');
}

function doGet(e) {
  var action = (e && e.parameter && e.parameter.action) ? e.parameter.action : '';
  if (action === 'ping') {
    var driveOk = false;
    var driveErr = '';
    try {
      DriveApp.getFolderById(DRIVE_FOLDER_ID).getName();
      driveOk = true;
    } catch (err) {
      driveErr = String(err && err.message ? err.message : err);
    }
    return jsonResponse_({
      ok: true,
      version: '2.3',
      hasPost: true,
      hasDelete: true,
      hasSince: true,
      driveAuthorized: driveOk,
      driveError: driveErr
    });
  }

  var since = (e && e.parameter && e.parameter.since) ? String(e.parameter.since).trim() : '';
  var ss = SpreadsheetApp.openById(SHEET_ID);
  var sh = ss.getSheetByName('紀錄');
  var n = sh.getLastRow() - 1;
  var v = n > 0 ? sh.getRange(2, 1, n, 11).getValues() : [];
  var out = [];
  for (var i = 0; i < v.length; i++) {
    var r = v[i];
    if (!r[0]) continue;
    if (r[0] instanceof Date) r[0] = Utilities.formatDate(r[0], 'Asia/Taipei', 'yyyy-MM-dd');
    var dStr = String(r[0]).trim();
    if (since && dStr < since) continue;
    out.push(r);
  }
  return jsonResponse_(out);
}

function doPost(e) {
  try {
    var expectedSecret = PropertiesService.getScriptProperties().getProperty('CHILEISHA_SECRET');
    if (!expectedSecret) {
      return jsonResponse_({ ok: false, error: 'GAS 尚未設定指令碼屬性 CHILEISHA_SECRET' });
    }

    var body = JSON.parse(e.postData.contents);
    if (!body || body.secret !== expectedSecret) {
      return jsonResponse_({ ok: false, error: 'Secret 驗證失敗 (401)' });
    }

    var action = String(body.action || 'create').trim();
    var lock = LockService.getScriptLock();
    lock.waitLock(25000);

    try {
      if (action === 'delete') {
        return handleDelete_(body);
      }

      var date = String(body.date || '').trim();
      var meal = String(body.meal || '').trim();
      var groups = body.groups || [];
      if (!date || !meal || groups.length === 0) {
        return jsonResponse_({ ok: false, error: '缺少 date、meal 或 groups' });
      }

      var folder = null;
      var rows = [];
      var writtenItemNames = [];
      var uploadedPhotoIds = [];

      for (var gi = 0; gi < groups.length; gi++) {
        var g = groups[gi];
        var gName = String(g.name || '餐點').trim();
        var photoIds = [];
        var photos = g.photos || [];

        if (photos.length > 0) {
          if (!folder) folder = DriveApp.getFolderById(DRIVE_FOLDER_ID);
          for (var pi = 0; pi < photos.length; pi++) {
            var ph = photos[pi];
            var suffix = pi > 0 ? ('_' + (pi + 1)) : '';
            var safeName = gName.replace(/[\\/:*?"<>|]/g, '_');
            var fileName = ph.filename || (date + '_' + meal + '_' + safeName + suffix + '.jpg');
            var bytes = Utilities.base64Decode(ph.base64);
            var blob = Utilities.newBlob(bytes, ph.mimeType || 'image/jpeg', fileName);
            var file = folder.createFile(blob);
            var fid = file.getId();
            photoIds.push(fid);
            uploadedPhotoIds.push(fid);
          }
        }

        var items = g.items || [];
        for (var ii = 0; ii < items.length; ii++) {
          var it = items[ii];
          var itemName = String(it[0] || '');
          writtenItemNames.push(itemName);
          rows.push([
            date,
            meal,
            itemName,
            String(it[1] || ''),
            toNum_(it[2]),
            toNum_(it[3]),
            toNum_(it[4]),
            toNum_(it[5]),
            toNum_(it[6]),
            String(it[7] || ''),
            ii === 0 ? photoIds.join(',') : ''
          ]);
        }
      }

      if (rows.length === 0) {
        return jsonResponse_({ ok: false, error: '沒有可寫入的食物細項' });
      }

      var ss = SpreadsheetApp.openById(SHEET_ID);
      var sh = ss.getSheetByName('紀錄');
      var lastRow = sh.getLastRow();
      var startRow = lastRow + 1;
      var neededEnd = startRow + rows.length - 1;
      var maxRows = sh.getMaxRows();
      if (neededEnd > maxRows) {
        sh.insertRowsAfter(maxRows, neededEnd - maxRows + 20);
      }

      sh.getRange(startRow, 1, rows.length, 11).setValues(rows);

      var totals = calcDailyTotals_(sh, date);
      var goals = readLatestGoals_(ss, date);
      var remaining = {
        kcal: round1_(goals.kcal - totals.kcal),
        carb: round1_(goals.carb - totals.carb),
        protein: round1_(goals.protein - totals.protein),
        fat: round1_(goals.fat - totals.fat),
        sodium: round1_(goals.sodium - totals.sodium)
      };

      return jsonResponse_({
        ok: true,
        writtenRange: '紀錄!A' + startRow + ':K' + neededEnd,
        rowCount: rows.length,
        writtenItemNames: writtenItemNames,
        uploadedPhotoIds: uploadedPhotoIds,
        totals: totals,
        goals: goals,
        remaining: remaining
      });
    } finally {
      lock.releaseLock();
    }
  } catch (err) {
    return jsonResponse_({ ok: false, error: String(err && err.message ? err.message : err) });
  }
}

function handleDelete_(body) {
  var date = String(body.date || '').trim();
  var meal = String(body.meal || '').trim();
  var itemNames = body.itemNames || [];
  var photoIds = body.photoIds || [];
  if (!date || !meal) {
    return jsonResponse_({ ok: false, error: '刪除紀錄缺少 date 或 meal' });
  }

  var ss = SpreadsheetApp.openById(SHEET_ID);
  var sh = ss.getSheetByName('紀錄');
  var lastRow = sh.getLastRow();
  var n = lastRow - 1;
  var vals = n > 0 ? sh.getRange(2, 1, n, 11).getValues() : [];

  var nameSet = {};
  for (var ni = 0; ni < itemNames.length; ni++) {
    nameSet[String(itemNames[ni]).trim()] = true;
  }
  var hasNameFilter = itemNames.length > 0;

  var deletedRows = 0;
  var trashedPhotos = [];
  for (var i = vals.length - 1; i >= 0; i--) {
    var r = vals[i];
    if (!r[0]) continue;
    var d = (r[0] instanceof Date)
      ? Utilities.formatDate(r[0], 'Asia/Taipei', 'yyyy-MM-dd')
      : String(r[0]).trim();
    var m = String(r[1] || '').trim();
    var fn = String(r[2] || '').trim();
    if (d === date && m === meal && (!hasNameFilter || nameSet[fn])) {
      var rowPhotos = String(r[10] || '').split(',');
      for (var pi = 0; pi < rowPhotos.length; pi++) {
        var pid = rowPhotos[pi].trim();
        if (pid) trashedPhotos.push(pid);
      }
      sh.deleteRows(i + 2, 1);
      deletedRows++;
    }
  }

  for (var k = 0; k < photoIds.length; k++) {
    var p = String(photoIds[k] || '').trim();
    if (p && trashedPhotos.indexOf(p) === -1) trashedPhotos.push(p);
  }
  for (var t = 0; t < trashedPhotos.length; t++) {
    try {
      DriveApp.getFileById(trashedPhotos[t]).setTrashed(true);
    } catch (_ignore) {}
  }

  return jsonResponse_({
    ok: true,
    deletedRows: deletedRows,
    trashedPhotoCount: trashedPhotos.length
  });
}

function calcDailyTotals_(sh, dateStr) {
  var n = sh.getLastRow() - 1;
  var vals = n > 0 ? sh.getRange(2, 1, n, 9).getValues() : [];
  var t = { kcal: 0, carb: 0, protein: 0, fat: 0, sodium: 0 };
  for (var i = 0; i < vals.length; i++) {
    var r = vals[i];
    if (!r[0]) continue;
    var d = (r[0] instanceof Date)
      ? Utilities.formatDate(r[0], 'Asia/Taipei', 'yyyy-MM-dd')
      : String(r[0]).trim();
    if (d === dateStr) {
      t.kcal += toNum_(r[4]);
      t.carb += toNum_(r[5]);
      t.protein += toNum_(r[6]);
      t.fat += toNum_(r[7]);
      t.sodium += toNum_(r[8]);
    }
  }
  t.kcal = round1_(t.kcal);
  t.carb = round1_(t.carb);
  t.protein = round1_(t.protein);
  t.fat = round1_(t.fat);
  t.sodium = round1_(t.sodium);
  return t;
}

function readLatestGoals_(ss, dateStr) {
  var def = { kcal: 2240, carb: 250, protein: 130, fat: 80, sodium: 2400 };
  var gSh = ss.getSheetByName('目標設定');
  if (!gSh) return def;
  var n = gSh.getLastRow() - 1;
  if (n <= 0) return def;
  var vals = gSh.getRange(2, 1, n, 6).getValues();
  var matched = null;
  for (var i = 0; i < vals.length; i++) {
    var r = vals[i];
    if (!r[0]) continue;
    var d = (r[0] instanceof Date)
      ? Utilities.formatDate(r[0], 'Asia/Taipei', 'yyyy-MM-dd')
      : String(r[0]).trim();
    if (d <= dateStr) matched = r;
  }
  if (!matched) return def;
  return {
    kcal: toNum_(matched[1]) || def.kcal,
    carb: toNum_(matched[2]) || def.carb,
    protein: toNum_(matched[3]) || def.protein,
    fat: toNum_(matched[4]) || def.fat,
    sodium: toNum_(matched[5]) || def.sodium
  };
}

function toNum_(v) {
  var n = Number(v);
  return isNaN(n) ? 0 : n;
}

function round1_(v) {
  return Math.round(v * 10) / 10;
}

function jsonResponse_(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
