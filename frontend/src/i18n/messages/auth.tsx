import type { ReactNode } from "react";

const en = {
  email: "Email",
  password: "Password",
  name: "Name",
  showPassword: "Show password",
  hidePassword: "Hide password",
  atLeast12: "At least 12 characters.",
  logIn: "Log in",
  login: {
    title: "Log in",
    demo: "Demo: user@example.com / user-password",
    noAccount: "No account?",
    createOne: "Create one",
    forgot: "Forgot your password?",
    code: "Authentication code",
    codeHint: "The 6-digit code from your authenticator app, or one of your backup codes.",
    loggingIn: "Logging in…",
    verify: "Verify",
    or: "or",
    passkey: "Log in with a passkey",
    waitingForPasskey: "Waiting for your passkey…",
    failed: "Login failed.",
  },
  register: {
    pageTitle: "Create account",
    title: "Create an account",
    description: "It only takes a few seconds.",
    alreadyRegistered: "Already registered?",
    closed: (logIn: ReactNode) => (
      <>Sign-up is closed for now. If you already have an account, {logIn}.</>
    ),
    closedLogIn: "log in",
    agree: (terms: ReactNode, privacy: ReactNode) => (
      <>
        I agree to the {terms} and the {privacy}
      </>
    ),
    creating: "Creating account…",
    create: "Create account",
    failed: "Registration failed.",
  },
  forgot: {
    title: "Forgot password",
    description: "We will email you a link to choose a new password.",
    backToLogIn: "Back to log in",
    sent: (email: string) =>
      `If ${email} has an account, a link to reset the password is on its way. It works once and expires in an hour.`,
    sending: "Sending…",
    send: "Send reset link",
    failed: "Could not send the link.",
  },
  reset: {
    title: "Choose a new password",
    description: "You will be logged out on every device.",
    done: (logIn: ReactNode) => (
      <>Your password was changed and every device was logged out. {logIn} with the new one.</>
    ),
    newPassword: "New password",
    repeat: "Repeat the new password",
    mismatch: "The passwords do not match.",
    saving: "Saving…",
    submit: "Set new password",
    failed: "Could not change the password.",
    invalid: (askAgain: ReactNode) => <>This link is invalid or has expired. {askAgain}.</>,
    askAgain: "Ask for a new one",
  },
  verify: {
    title: "Confirm email address",
    checking: "Checking the link from your email.",
    invalid: "This link is invalid or has expired. Log in to send a new one.",
    done: (next: ReactNode) => <>Your email address is confirmed. {next}</>,
    continue: "Continue",
    bannerTitle: "Confirm your email address",
    bannerSent: (email: string) => `We sent a link to ${email}. Open it to confirm the address.`,
    bannerResent: (email: string) => `A new link is on its way to ${email}.`,
    sendAgain: "Send again",
  },
  emailChange: {
    title: "Confirm new email address",
    invalid: "This link is invalid or has expired.",
    askAgain: "Log in and ask for a new one on the Account page.",
    done: (logIn: ReactNode) => (
      <>
        Your email address was changed and every device was logged out. {logIn} with the new
        address.
      </>
    ),
  },
  terms: {
    title: "Please review our terms",
    text: (terms: ReactNode, privacy: ReactNode, version: string) => (
      <>
        To keep using the app, agree to the {terms} and the {privacy} (version {version}).
      </>
    ),
    agree: "I agree",
  },
  passkey: {
    unsupported: "This browser does not support passkeys.",
    ipAddress: (host: string) =>
      `Passkeys do not work on an IP address. Open this page at localhost or your domain instead of ${host}.`,
    needsHttps: "Passkeys need HTTPS.",
  },
};

const ja: typeof en = {
  email: "メールアドレス",
  password: "パスワード",
  name: "名前",
  showPassword: "パスワードを表示",
  hidePassword: "パスワードを隠す",
  atLeast12: "12文字以上。",
  logIn: "ログイン",
  login: {
    title: "ログイン",
    demo: "お試し：user@example.com / user-password",
    noAccount: "アカウントがない？",
    createOne: "作る",
    forgot: "パスワードを忘れたとき",
    code: "確認コード",
    codeHint: "認証アプリの6けたのコード、または予備コードの1つ。",
    loggingIn: "ログイン中…",
    verify: "確認",
    or: "または",
    passkey: "パスキーでログイン",
    waitingForPasskey: "パスキーを待っています…",
    failed: "ログインできませんでした。",
  },
  register: {
    pageTitle: "アカウントを作る",
    title: "アカウントを作る",
    description: "数秒で終わります。",
    alreadyRegistered: "登録ずみ？",
    closed: (logIn: ReactNode) => (
      <>いまは新しい登録を受けつけていません。アカウントがある人は{logIn}してください。</>
    ),
    closedLogIn: "ログイン",
    agree: (terms: ReactNode, privacy: ReactNode) => (
      <>
        {terms}と{privacy}に同意します
      </>
    ),
    creating: "作成中…",
    create: "アカウントを作る",
    failed: "登録できませんでした。",
  },
  forgot: {
    title: "パスワードを忘れたとき",
    description: "新しいパスワードを決めるリンクをメールで送ります。",
    backToLogIn: "ログインに戻る",
    sent: (email: string) =>
      `${email} のアカウントがあれば、パスワードを決め直すリンクを送りました。1回だけ使えて、1時間で切れます。`,
    sending: "送信中…",
    send: "リンクを送る",
    failed: "リンクを送れませんでした。",
  },
  reset: {
    title: "新しいパスワードを決める",
    description: "すべての端末でログアウトします。",
    done: (logIn: ReactNode) => (
      <>
        パスワードを変え、すべての端末をログアウトしました。新しいパスワードで{logIn}してください。
      </>
    ),
    newPassword: "新しいパスワード",
    repeat: "新しいパスワード（もう一度）",
    mismatch: "パスワードが一致しません。",
    saving: "保存中…",
    submit: "パスワードを決める",
    failed: "パスワードを変えられませんでした。",
    invalid: (askAgain: ReactNode) => <>このリンクは使えないか、期限が切れています。{askAgain}。</>,
    askAgain: "新しいリンクをもらう",
  },
  verify: {
    title: "メールアドレスの確認",
    checking: "メールのリンクを確かめています。",
    invalid: "このリンクは使えないか、期限が切れています。ログインすると新しいリンクを送れます。",
    done: (next: ReactNode) => <>メールアドレスを確認しました。{next}</>,
    continue: "続ける",
    bannerTitle: "メールアドレスを確認してください",
    bannerSent: (email: string) => `${email} にリンクを送りました。開くと確認が終わります。`,
    bannerResent: (email: string) => `${email} に新しいリンクを送りました。`,
    sendAgain: "もう一度送る",
  },
  emailChange: {
    title: "新しいメールアドレスの確認",
    invalid: "このリンクは使えないか、期限が切れています。",
    askAgain: "ログインして、アカウントのページで新しいリンクを頼んでください。",
    done: (logIn: ReactNode) => (
      <>
        メールアドレスを変え、すべての端末をログアウトしました。新しいアドレスで{logIn}
        してください。
      </>
    ),
  },
  terms: {
    title: "規約を確認してください",
    text: (terms: ReactNode, privacy: ReactNode, version: string) => (
      <>
        使いつづけるには、{terms}と{privacy}（版 {version}）に同意してください。
      </>
    ),
    agree: "同意する",
  },
  passkey: {
    unsupported: "このブラウザはパスキーに対応していません。",
    ipAddress: (host: string) =>
      `パスキーは IP アドレスでは使えません。${host} ではなく、localhost かドメイン名でこのページを開いてください。`,
    needsHttps: "パスキーには HTTPS が必要です。",
  },
};

const messages = { en, ja };

export default messages;
