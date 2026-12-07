// 한국어 조사: 마지막 글자에 받침이 있으면 앞의 것, 없으면 뒤의 것.
function hasBatchim(word: string): boolean {
  const ch = word.trim().slice(-1);
  const code = ch.charCodeAt(0);
  if (code < 0xac00 || code > 0xd7a3) return false;
  return (code - 0xac00) % 28 !== 0;
}

/** 을/를 */
export const eul = (w: string) => w + (hasBatchim(w) ? '을' : '를');
/** 이/가 */
export const iga = (w: string) => w + (hasBatchim(w) ? '이' : '가');
