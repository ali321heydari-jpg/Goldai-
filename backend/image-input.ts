export type ImageMime = "image/jpeg" | "image/png" | "image/webp";

export type ImageAnalysisInput = {
  requestId: string;
  imageBase64: string;
  mimeType: ImageMime;
  instrument?: "XAUUSD" | "GOLD18_IR" | "MELTED_GOLD_IR" | "UNKNOWN";
  timeframe?: "M1" | "M5" | "M10" | "M15" | "M30" | "H1" | "H2" | "UNKNOWN";
  note?: string;
};

const MAX_IMAGE_BYTES = 2 * 1024 * 1024;
const MAX_BASE64_CHARS = Math.ceil(MAX_IMAGE_BYTES / 3) * 4;

function decodeBase64(value: string): Uint8Array | null {
  if (!value || value.length > MAX_BASE64_CHARS || value.length % 4 !== 0 ||
      !/^(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?$/.test(value)) {
    return null;
  }
  try {
    const binary = atob(value);
    if (binary.length === 0 || binary.length > MAX_IMAGE_BYTES) return null;
    return Uint8Array.from(binary, (char) => char.charCodeAt(0));
  } catch {
    return null;
  }
}

function matchesMime(bytes: Uint8Array, mime: ImageMime): boolean {
  if (mime === "image/jpeg") {
    return bytes.length >= 3 && bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff;
  }
  if (mime === "image/png") {
    return bytes.length >= 8 && bytes[0] === 0x89 && bytes[1] === 0x50 &&
      bytes[2] === 0x4e && bytes[3] === 0x47 && bytes[4] === 0x0d &&
      bytes[5] === 0x0a && bytes[6] === 0x1a && bytes[7] === 0x0a;
  }
  return bytes.length >= 12 &&
    String.fromCharCode(...bytes.slice(0, 4)) === "RIFF" &&
    String.fromCharCode(...bytes.slice(8, 12)) === "WEBP";
}

export function validateImageAnalysisInput(value: unknown):
  | { ok: true; input: ImageAnalysisInput; bytes: Uint8Array }
  | { ok: false; reason: "invalid_schema" | "invalid_base64" | "unsupported_mime" | "mime_signature_mismatch" } {
  if (!value || typeof value !== "object") return { ok: false, reason: "invalid_schema" };
  const x = value as Record<string, unknown>;
  if (typeof x.requestId !== "string" || !x.requestId.trim() || x.requestId.length > 128 ||
      typeof x.imageBase64 !== "string" ||
      !["image/jpeg", "image/png", "image/webp"].includes(String(x.mimeType)) ||
      (x.instrument !== undefined && !["XAUUSD", "GOLD18_IR", "MELTED_GOLD_IR", "UNKNOWN"].includes(String(x.instrument))) ||
      (x.timeframe !== undefined && !["M1", "M5", "M10", "M15", "M30", "H1", "H2", "UNKNOWN"].includes(String(x.timeframe))) ||
      (x.note !== undefined && (typeof x.note !== "string" || x.note.length > 1000))) {
    return { ok: false, reason: "invalid_schema" };
  }
  const bytes = decodeBase64(x.imageBase64);
  if (!bytes) return { ok: false, reason: "invalid_base64" };
  const mimeType = x.mimeType as ImageMime;
  if (!matchesMime(bytes, mimeType)) return { ok: false, reason: "mime_signature_mismatch" };
  return {
    ok: true,
    input: {
      requestId: x.requestId,
      imageBase64: x.imageBase64,
      mimeType,
      ...(x.instrument ? { instrument: x.instrument as ImageAnalysisInput["instrument"] } : {}),
      ...(x.timeframe ? { timeframe: x.timeframe as ImageAnalysisInput["timeframe"] } : {}),
      ...(x.note ? { note: x.note as string } : {}),
    },
    bytes,
  };
}
