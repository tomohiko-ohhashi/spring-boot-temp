const en = {
  products: "Products",
  loadFailed: (status: number) => `Could not load products (${status}).`,
  noMatch: (q: string) => `No product matches “${q}”.`,
  none: "No products yet.",
  search: "Search",
  searchLabel: "Search products",
  searchPlaceholder: "Search by name or SKU",
  add: "Add to cart",
  added: (name: string) => `Added ${name} to the cart.`,
  cart: "Cart",
  keptUntil: (date: string) => `Kept until ${date} if left untouched`,
  empty: "Empty",
  cartLoadFailed: (message: string) => `Could not load the cart: ${message}`,
  cartEmpty: "Your cart is empty.",
  oneLess: (name: string) => `One less ${name}`,
  oneMore: (name: string) => `One more ${name}`,
  quantity: "Quantity",
  remove: (name: string) => `Remove ${name}`,
  total: (count: number) => `Total (${count} ${count === 1 ? "item" : "items"})`,
  rates: (date: string) => `ECB reference rates of ${date}`,
};

const ja: typeof en = {
  products: "商品",
  loadFailed: (status: number) => `商品を読みこめませんでした（${status}）。`,
  noMatch: (q: string) => `「${q}」に合う商品はありません。`,
  none: "商品はまだありません。",
  search: "検索",
  searchLabel: "商品を検索",
  searchPlaceholder: "名前か SKU で検索",
  add: "カートに入れる",
  added: (name: string) => `${name} をカートに入れました。`,
  cart: "カート",
  keptUntil: (date: string) => `さわらなければ ${date} まで残ります`,
  empty: "空にする",
  cartLoadFailed: (message: string) => `カートを読みこめませんでした：${message}`,
  cartEmpty: "カートは空です。",
  oneLess: (name: string) => `${name} を1つ減らす`,
  oneMore: (name: string) => `${name} を1つ増やす`,
  quantity: "数",
  remove: (name: string) => `${name} を外す`,
  total: (count: number) => `合計（${count} 点）`,
  rates: (date: string) => `ECB の参考レート（${date}）`,
};

const messages = { en, ja };

export default messages;
