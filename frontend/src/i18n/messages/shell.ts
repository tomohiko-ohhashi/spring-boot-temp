const en = {
  nav: { notes: "Notes", shop: "Shop", graphql: "GraphQL", admin: "Admin" },
  notifications: "Notifications",
  notificationsUnread: (count: number) => `Notifications, ${count} unread`,
  errorTitle: "Something went wrong",
  errorText:
    "This page could not be shown. Trying again often helps; if it does not, come back in a little while.",
  globalErrorText: "The app could not start. Please try again.",
  notFound: {
    title: "Page not found",
    heading: "This page went for a walk",
    text: "It moved, or it never existed. The ghost has been looking for it too. Poke the ghost if you like; it will not mind.",
    home: "Take me home",
    notes: "Open my notes",
    poke: "Poke the ghost",
    lines: [
      "Boo! (Sorry. Reflex.)",
      "I'm not the page you're looking for.",
      "I checked under the sofa. Nothing.",
      "Have you tried the home page? I hear it's lovely.",
      "Okay, a secret: I'm 100% vector. Scales forever.",
      "You really like poking ghosts, huh.",
    ],
  },
};

const ja: typeof en = {
  nav: { notes: "メモ", shop: "ショップ", graphql: "GraphQL", admin: "管理" },
  notifications: "お知らせ",
  notificationsUnread: (count: number) => `お知らせ（未読 ${count} 件）`,
  errorTitle: "うまく表示できませんでした",
  errorText:
    "このページを表示できませんでした。もう一度試すと直ることが多いです。だめなら、少し時間をおいてから来てください。",
  globalErrorText: "アプリを起動できませんでした。もう一度試してください。",
  notFound: {
    title: "ページが見つかりません",
    heading: "このページはお散歩中です",
    text: "移動したか、はじめからなかったようです。おばけも探してくれています。つついても怒りません。",
    home: "トップへ",
    notes: "メモを開く",
    poke: "おばけをつつく",
    lines: [
      "ばあ！（ごめん、くせで）",
      "キミが探しているページは、ボクじゃないよ。",
      "ソファの下も見たけど、なかった。",
      "トップページは見た？いいところらしいよ。",
      "ひみつだけど、ボクは 100% ベクター。どこまでも大きくなれる。",
      "ほんとにおばけをつつくのが好きだね。",
    ],
  },
};

const messages = { en, ja };

export default messages;
