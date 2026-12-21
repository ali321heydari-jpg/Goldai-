import test from "node:test";
import assert from "node:assert/strict";
import { validateImageAnalysisInput } from "./image-input.ts";

const png = "iVBORw0KGgoAAAANSUhEUg==";

test("accepts a bounded PNG whose signature matches its declared MIME", () => {
  const result = validateImageAnalysisInput({ requestId: "image-test-1", imageBase64: png, mimeType: "image/png", instrument: "XAUUSD", timeframe: "M5" });
  assert.equal(result.ok, true);
  if (result.ok) assert.equal(result.bytes.length, 16);
});

test("rejects a MIME spoof where PNG bytes are declared as JPEG", () => {
  const result = validateImageAnalysisInput({ requestId: "image-test-1", imageBase64: png, mimeType: "image/jpeg" });
  assert.deepEqual(result, { ok: false, reason: "mime_signature_mismatch" });
});

test("rejects malformed base64 and unsupported MIME types", () => {
  assert.equal(validateImageAnalysisInput({ requestId: "image-test-1", imageBase64: "not base64!", mimeType: "image/png" }).ok, false);
  assert.deepEqual(validateImageAnalysisInput({ requestId: "image-test-1", imageBase64: png, mimeType: "image/gif" }), { ok: false, reason: "invalid_schema" });
});

test("rejects unsupported timeframe and oversized user note", () => {
  assert.equal(validateImageAnalysisInput({ requestId: "image-test-1", imageBase64: png, mimeType: "image/png", timeframe: "M3" }).ok, false);
  assert.equal(validateImageAnalysisInput({ requestId: "image-test-1", imageBase64: png, mimeType: "image/png", note: "x".repeat(1001) }).ok, false);
});

test("rejects payloads above the 2 MiB decoded limit", () => {
  const bytes = new Uint8Array(2 * 1024 * 1024 + 1);
  bytes.set([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
  let binary = "";
  for (let i = 0; i < bytes.length; i += 8192) {
    binary += String.fromCharCode(...bytes.subarray(i, Math.min(i + 8192, bytes.length)));
  }
  const encoded = btoa(binary);
  assert.deepEqual(validateImageAnalysisInput({ requestId: "image-test-1", imageBase64: encoded, mimeType: "image/png" }), { ok: false, reason: "invalid_base64" });
});


test("rejects missing, blank, and oversized image request IDs", () => {
  assert.deepEqual(validateImageAnalysisInput({ imageBase64: png, mimeType: "image/png" }), { ok: false, reason: "invalid_schema" });
  assert.deepEqual(validateImageAnalysisInput({ requestId: "   ", imageBase64: png, mimeType: "image/png" }), { ok: false, reason: "invalid_schema" });
  assert.deepEqual(validateImageAnalysisInput({ requestId: "x".repeat(129), imageBase64: png, mimeType: "image/png" }), { ok: false, reason: "invalid_schema" });
});
