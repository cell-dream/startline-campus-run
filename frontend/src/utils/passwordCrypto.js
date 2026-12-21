// 登录 / 注册密码传输加密：RSA-OAEP(SHA-256)，浏览器 Web Crypto API。
// 注意：crypto.subtle 只在安全上下文可用；localhost / 127.0.0.1 与 HTTPS 均可用。

function base64ToBytes(base64) {
  const binary = atob(base64)
  const bytes = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i)
  }
  return bytes
}

function bytesToBase64(bytes) {
  let binary = ''
  const chunk = 0x8000
  for (let i = 0; i < bytes.length; i += chunk) {
    binary += String.fromCharCode(...bytes.subarray(i, i + chunk))
  }
  return btoa(binary)
}

export async function encryptPassword(plainPassword, publicKeyBase64) {
  const subtle = globalThis.crypto?.subtle
  if (!subtle) {
    throw new Error('当前环境不支持密码加密，请使用 HTTPS 或 localhost 访问')
  }
  if (!publicKeyBase64) {
    throw new Error('缺少服务端公钥')
  }
  const publicKey = await subtle.importKey(
    'spki',
    base64ToBytes(publicKeyBase64),
    { name: 'RSA-OAEP', hash: 'SHA-256' },
    false,
    ['encrypt']
  )
  const data = new TextEncoder().encode(String(plainPassword ?? ''))
  const encrypted = await subtle.encrypt({ name: 'RSA-OAEP' }, publicKey, data)
  return bytesToBase64(new Uint8Array(encrypted))
}
