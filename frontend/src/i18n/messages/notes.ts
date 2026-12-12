const en = {
  title: "Notes",
  new: "New note",
  add: "Add note",
  added: "Note added.",
  loadFailed: (message: string) => `Could not load notes: ${message}`,
  none: "No notes yet. Write your first one.",
  saved: "Note saved.",
  conflict: "Someone else changed this note. It has been reloaded.",
  updated: (when: string) => `Updated ${when}`,
  deleteTitle: "Delete this note?",
  deleteText: (title: string) => `“${title}” will be gone for good.`,
  deleted: "Note deleted.",
  fieldTitle: "Title",
  fieldBody: "Body",
  files: {
    count: (n: number) => (n === 1 ? "1 file" : `${n} files`),
    loadFailed: (message: string) => `Could not load files: ${message}`,
    wrongType: (types: string) => `Only these file types can be attached: ${types}.`,
    empty: "The file is empty.",
    tooBig: (max: string) => `Files can be at most ${max}.`,
    attached: (name: string) => `Attached ${name}.`,
    uploading: "Uploading...",
    attach: "Attach a file",
    full: (count: number) => `This note has the most files it can hold (${count}).`,
    limits: (size: string, count: number, types: string) =>
      `Up to ${size} each, ${count} per note: ${types}`,
    download: (name: string) => `Download ${name}`,
    delete: (name: string) => `Delete ${name}`,
    deleted: (name: string) => `Deleted ${name}.`,
  },
};

const ja: typeof en = {
  title: "メモ",
  new: "新しいメモ",
  add: "メモを追加",
  added: "メモを追加しました。",
  loadFailed: (message: string) => `メモを読みこめませんでした：${message}`,
  none: "メモはまだありません。最初の1つを書いてみましょう。",
  saved: "メモを保存しました。",
  conflict: "ほかの人がこのメモを変えました。読みこみ直しました。",
  updated: (when: string) => `${when} 更新`,
  deleteTitle: "このメモを削除しますか？",
  deleteText: (title: string) => `「${title}」は元に戻せません。`,
  deleted: "メモを削除しました。",
  fieldTitle: "タイトル",
  fieldBody: "本文",
  files: {
    count: (n: number) => `ファイル ${n} 個`,
    loadFailed: (message: string) => `ファイルを読みこめませんでした：${message}`,
    wrongType: (types: string) => `添付できるのは次の種類だけです：${types}。`,
    empty: "ファイルが空です。",
    tooBig: (max: string) => `ファイルは ${max} までです。`,
    attached: (name: string) => `${name} を添付しました。`,
    uploading: "アップロード中...",
    attach: "ファイルを添付",
    full: (count: number) => `このメモにはもう添付できません（最大 ${count} 個）。`,
    limits: (size: string, count: number, types: string) =>
      `1つ ${size} まで、1つのメモに ${count} 個まで：${types}`,
    download: (name: string) => `${name} をダウンロード`,
    delete: (name: string) => `${name} を削除`,
    deleted: (name: string) => `${name} を削除しました。`,
  },
};

const messages = { en, ja };

export default messages;
