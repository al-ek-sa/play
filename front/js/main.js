import { lab1, historyLv } from './user/lab1.js';
import { auth } from './editor/auth.js';
import { batch } from './user/file.js';
import { HistoryWebSocket } from './history/history-websocket.js';

document.addEventListener("DOMContentLoaded", () => {
  initIfExists("areaForm", auth);
  initIfExists("form-lab1", lab1);
  initIfExists("history", historyLv);
  initIfExists("file", batch);

  if (document.getElementById("history") || document.getElementById("form-lab1")) {
    HistoryWebSocket.connect();
  }
});

function initIfExists(id, callback) {
  if (document.getElementById(id)) {
    callback();
  }
}
