/**
 * Tells a field's own typing coming back as its `value` apart from a change made by the app (a reset, a loaded text).
 * The value can come back late (sheets are drawn one step later) or skip steps while typing fast, so everything the
 * field reported stays "ours" until it, or something newer, has come back.
 */
export class TypedEcho {
  private waiting: string[] = [];
  constructor(private last: string) {}

  /** the user typed: the field now says `text` */
  typed(text: string) {
    this.waiting.push(text);
    if (this.waiting.length > 200) this.waiting.shift();
  }

  /** `value` came from the app: true = the app itself changed it, so the field must be rewritten */
  fromApp(value: string): boolean {
    if (value === this.last && !this.waiting.length) return false;
    const at = this.waiting.lastIndexOf(value);
    this.last = value;
    if (at >= 0) { this.waiting.splice(0, at + 1); return false; }
    this.waiting = [];
    return true;
  }
}
