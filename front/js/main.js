import { lab1, historyLv } from './user/lab1.js';
import { auth } from './editor/auth.js';
import { batch } from './user/file.js';
import { HistoryWebSocket } from './history/history-websocket.js';

document.addEventListener("DOMContentLoaded", () => {
  const isEditorPage = Boolean(document.getElementById("areaForm"));
  const isUserPage = Boolean(document.getElementById("form-lab1"));

  if (isEditorPage) auth();
  if (isUserPage) {
    lab1();
    historyLv();
    HistoryWebSocket.connect();
  }

  if (document.getElementById("file")) batch();
});
