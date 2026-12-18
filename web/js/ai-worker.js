import { chooseBestMove } from "./chess-ai.js";

function normalizeMap(maybeMap) {
  if (maybeMap instanceof Map) return maybeMap;
  if (Array.isArray(maybeMap)) return new Map(maybeMap);
  if (maybeMap && typeof maybeMap === "object") return new Map(Object.entries(maybeMap));
  return new Map();
}

self.onmessage = (event) => {
  const { requestId, snapshot, difficulty } = event.data || {};
  try {
    const normalized = {
      ...snapshot,
      board: normalizeMap(snapshot?.board),
      positionCounts: normalizeMap(snapshot?.positionCounts),
    };
    const move = chooseBestMove(normalized, difficulty);
    self.postMessage({ requestId, move, error: null });
  } catch (err) {
    self.postMessage({ requestId, move: null, error: String(err?.message || err) });
  }
};
