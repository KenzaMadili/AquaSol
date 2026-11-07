/**
 * Builds a fake JWT for tests. Only the payload matters: the signature is never checked
 * in the browser.
 */
export function createToken(expiresInSeconds) {
  const payload = { sub: "1", exp: Math.floor(Date.now() / 1000) + expiresInSeconds };
  return `header.${btoa(JSON.stringify(payload))}.signature`;
}