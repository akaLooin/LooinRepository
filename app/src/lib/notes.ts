import type { Note } from "../data/types";

/** 메모장 order: pinned first, then the latest changed. */
export const sortNotes = (notes: Note[]): Note[] =>
  [...notes].sort((a, b) => Number(!!b.pinned) - Number(!!a.pinned) || (a.updatedAt < b.updatedAt ? 1 : a.updatedAt > b.updatedAt ? -1 : 0));
