const en = {
  appName: "App",
  loading: "Loading...",
  loadMore: "Load more",
  tryAgain: "Try again",
  save: "Save",
  saving: "Saving...",
  cancel: "Cancel",
  delete: "Delete",
  close: "Close",
  edit: "Edit",
  back: "Back",
  logOut: "Log out",
  theme: {
    system: "Theme: system",
    light: "Theme: light",
    dark: "Theme: dark",
    change: (current: string) => `${current} (change)`,
  },
  roles: { USER: "User", SUPPORT: "Support", ADMIN: "Admin" } as Record<string, string>,
};

const ja: typeof en = {
  appName: "App",
  loading: "読み込み中...",
  loadMore: "もっと見る",
  tryAgain: "もう一度",
  save: "保存",
  saving: "保存中...",
  cancel: "キャンセル",
  delete: "削除",
  close: "閉じる",
  edit: "編集",
  back: "戻る",
  logOut: "ログアウト",
  theme: {
    system: "テーマ：OS に合わせる",
    light: "テーマ：ライト",
    dark: "テーマ：ダーク",
    change: (current: string) => `${current}（切りかえ）`,
  },
  roles: { USER: "ユーザー", SUPPORT: "サポート", ADMIN: "管理者" },
};

const messages = { en, ja };

export default messages;
