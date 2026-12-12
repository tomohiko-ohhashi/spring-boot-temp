const en = {
  required: "Required.",
  minLength: (n: number) => `At least ${n} characters.`,
  maxLength: (n: number) => `At most ${n} characters.`,
  min: (n: number) => `Must be ${n} or more.`,
  max: (n: number) => `Must be ${n} or less.`,
  email: "Enter a valid email address.",
  format: "Invalid format.",
  failed: "Request validation failed.",
};

const ja: typeof en = {
  required: "入力してください。",
  minLength: (n: number) => `${n}文字以上にしてください。`,
  maxLength: (n: number) => `${n}文字以内にしてください。`,
  min: (n: number) => `${n}以上にしてください。`,
  max: (n: number) => `${n}以下にしてください。`,
  email: "正しいメールアドレスを入れてください。",
  format: "形式が正しくありません。",
  failed: "入力に誤りがあります。",
};

const messages = { en, ja };

export default messages;
