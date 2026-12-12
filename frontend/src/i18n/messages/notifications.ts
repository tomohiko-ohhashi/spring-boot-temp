const en = {
  markAllRead: "Mark all as read",
  loadFailed: (message: string) => `Could not load notifications: ${message}`,
  none: "Nothing here yet.",
  unread: "Unread: ",
};

const ja: typeof en = {
  markAllRead: "すべて既読にする",
  loadFailed: (message: string) => `お知らせを読みこめませんでした：${message}`,
  none: "まだ何もありません。",
  unread: "未読：",
};

const messages = { en, ja };

export default messages;
