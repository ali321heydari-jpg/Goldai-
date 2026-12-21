import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";

test("Android manifest disables cleartext network traffic", async () => {
  const manifest = await readFile(
    new URL("../app/src/main/AndroidManifest.xml", import.meta.url),
    "utf8"
  );
  assert.match(manifest, /android:usesCleartextTraffic="false"/);
  assert.doesNotMatch(manifest, /android:usesCleartextTraffic="true"/);
});

test("Android manifest disables automatic app-data backup", async () => {
  const manifest = await readFile(
    new URL("../app/src/main/AndroidManifest.xml", import.meta.url),
    "utf8"
  );
  assert.match(manifest, /android:allowBackup="false"/);
});
