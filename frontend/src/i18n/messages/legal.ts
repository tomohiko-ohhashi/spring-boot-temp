const en = {
  terms: "Terms of Service",
  privacy: "Privacy Policy",
  updated: (date: string) => `Last updated ${date}`,
  sample:
    "This is sample text that comes with the template. It is not legal advice; replace it before you launch.",
};

const ja: typeof en = {
  terms: "利用規約",
  privacy: "プライバシーポリシー",
  updated: (date: string) => `最終更新 ${date}`,
  sample:
    "これはテンプレートについてくる見本の文です。法律の助言ではありません。公開する前に書きかえてください。",
};

const messages = { en, ja };

export default messages;
