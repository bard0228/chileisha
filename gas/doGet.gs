/**
 * 吃了啥 Live Sync（GAS Web App）
 * 回傳「紀錄」A:K（第 11 欄 = 照片 Drive 檔案 ID，逗號分隔），網站據此顯示 Drive 縮圖。
 * 部署：貼到原本的 Apps Script 專案，取代舊的 doGet →「部署 > 管理部署作業 > 編輯 > 版本：新版本 > 部署」（網址不變）。
 */
function doGet() {
  var ss = SpreadsheetApp.openById('1J-x0j28NAYFO6hp1FGoy5IMOX3Vlg6XmA89voImYk14');
  var sh = ss.getSheetByName('紀錄');
  var n = sh.getLastRow() - 1;
  var v = n > 0 ? sh.getRange(2, 1, n, 11).getValues() : [];
  var out = [];
  for (var i = 0; i < v.length; i++) {
    var r = v[i];
    if (!r[0]) continue;
    if (r[0] instanceof Date) r[0] = Utilities.formatDate(r[0], 'Asia/Taipei', 'yyyy-MM-dd');
    out.push(r);
  }
  return ContentService.createTextOutput(JSON.stringify(out)).setMimeType(ContentService.MimeType.JSON);
}
