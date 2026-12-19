/**
 * E2E 用极简 Redis 客户端（原生 net + RESP 协议）。
 * - 仅用于读取图形验证码答案、查询/清理 E2E 专用库（DB 14）中的限流与缓存 key
 * - 不依赖任何第三方库；连接参数来自环境变量（由 scripts/e2e.sh 通过 scripts/_env.sh 导出）
 * - 命令行：node frontend/e2e/redis.js flush   → 清空 DB 14
 */
import net from 'node:net'

/** E2E 环境 Redis 连接配置（与 application-e2e.yml 的 database: 14 保持一致） */
export const REDIS_E2E = {
  host: process.env.LIGHTERP_REDIS_HOST || '192.168.8.131',
  port: Number(process.env.LIGHTERP_REDIS_PORT || 6379),
  password: process.env.LIGHTERP_REDIS_PASSWORD || '',
  db: 14
}

/**
 * 将命令参数编码为 RESP 数组（二进制安全，UTF-8）。
 * @param {string[]} args 命令与参数
 * @returns {Buffer} RESP 编码后的字节
 */
function encodeCommand(args) {
  const chunks = [Buffer.from(`*${args.length}\r\n`, 'utf8')]
  for (const a of args) {
    const buf = Buffer.from(String(a), 'utf8')
    chunks.push(Buffer.from(`$${buf.length}\r\n`, 'utf8'))
    chunks.push(buf)
    chunks.push(Buffer.from('\r\n', 'utf8'))
  }
  return Buffer.concat(chunks)
}

/**
 * 从缓冲区按 RESP 协议解析一条完整响应（支持 + - : $ * 五种类型）。
 * @param {Buffer} buf 当前缓冲区
 * @param {number} offset 起始偏移
 * @returns {{value: *, next: number}|null} 解析结果；数据不完整时返回 null
 */
function parseReply(buf, offset) {
  if (offset >= buf.length) return null
  const type = String.fromCharCode(buf[offset])
  const lineEnd = buf.indexOf('\r\n', offset)
  if (lineEnd === -1) return null
  const line = buf.subarray(offset + 1, lineEnd).toString('utf8')
  const afterLine = lineEnd + 2
  if (type === '+') return { value: line, next: afterLine }
  if (type === '-') return { value: { error: line }, next: afterLine }
  if (type === ':') return { value: Number(line), next: afterLine }
  if (type === '$') {
    const len = Number(line)
    if (len === -1) return { value: null, next: afterLine }
    const end = afterLine + len
    if (buf.length < end + 2) return null
    return { value: buf.subarray(afterLine, end).toString('utf8'), next: end + 2 }
  }
  if (type === '*') {
    const count = Number(line)
    if (count === -1) return { value: null, next: afterLine }
    const arr = []
    let cur = afterLine
    for (let i = 0; i < count; i++) {
      const r = parseReply(buf, cur)
      if (!r) return null
      arr.push(r.value)
      cur = r.next
    }
    return { value: arr, next: cur }
  }
  throw new Error(`未知的 RESP 响应类型：${type}`)
}

/**
 * 建立到 E2E Redis 的连接并顺序完成 AUTH / SELECT。
 * @returns {Promise<{socket: net.Socket, send: (args: string[]) => Promise<*>}>} 连接与命令发送函数
 */
function connect() {
  return new Promise((resolve, reject) => {
    const socket = net.createConnection({ host: REDIS_E2E.host, port: REDIS_E2E.port })
    let buffer = Buffer.alloc(0)
    let waiter = null
    let settled = false

    const feed = () => {
      if (!waiter) return
      const parsed = parseReply(buffer, 0)
      if (!parsed) return
      buffer = buffer.subarray(parsed.next)
      const w = waiter
      waiter = null
      w(parsed.value)
    }

    socket.on('data', (chunk) => {
      buffer = Buffer.concat([buffer, chunk])
      feed()
    })
    socket.on('error', (err) => {
      if (!settled) {
        settled = true
        reject(err)
      }
    })

    const send = (args) =>
      new Promise((res) => {
        socket.write(encodeCommand(args))
        waiter = res
      })
    const checkError = (v) => {
      if (v && typeof v === 'object' && v.error) throw new Error(`Redis 命令失败：${v.error}`)
      return v
    }

    const handshake = []
    if (REDIS_E2E.password) handshake.push(['AUTH', REDIS_E2E.password])
    handshake.push(['SELECT', String(REDIS_E2E.db)])
    ;(async () => {
      try {
        for (const cmd of handshake) checkError(await send(cmd))
        settled = true
        resolve({ socket, send: (args) => send(args).then(checkError) })
      } catch (e) {
        settled = true
        socket.destroy()
        reject(e)
      }
    })()
  })
}

/**
 * 执行一条 Redis 命令（每次独立连接，自动 AUTH/SELECT 并关闭）。
 * @param {...string} args 命令及参数
 * @returns {Promise<*>} Redis 响应值
 */
export async function redisCommand(...args) {
  const { socket, send } = await connect()
  try {
    return await send(args)
  } finally {
    socket.end()
  }
}

/**
 * 读取图形验证码答案（key: lighterp:auth:captcha:{uuid}）。
 * @param {string} uuid 验证码标识
 * @returns {Promise<string|null>} 验证码答案（小写），不存在返回 null
 */
export async function getCaptchaCode(uuid) {
  return redisCommand('GET', `lighterp:auth:captcha:${uuid}`)
}

/**
 * 按模式删除 key（KEYS + DEL，仅用于 E2E 库内少量 key）。
 * @param {string} pattern key 匹配模式
 * @returns {Promise<number>} 删除数量
 */
export async function deleteByPattern(pattern) {
  const keys = await redisCommand('KEYS', pattern)
  if (!Array.isArray(keys) || keys.length === 0) return 0
  // 分片删除，避免单条命令参数过多
  let removed = 0
  for (let i = 0; i < keys.length; i += 200) {
    removed += Number(await redisCommand('DEL', ...keys.slice(i, i + 200))) || 0
  }
  return removed
}

/**
 * 清空 E2E 专用 Redis 库（DB 14），用于每次 E2E 运行前的确定性重置。
 * @returns {Promise<string>} FLUSHDB 响应
 */
export async function flushE2eDb() {
  return redisCommand('FLUSHDB')
}

// 命令行入口：node frontend/e2e/redis.js flush
if (process.argv[1] && process.argv[1].replace(/\\/g, '/').endsWith('frontend/e2e/redis.js')) {
  if (process.argv[2] === 'flush') {
    flushE2eDb()
      .then((r) => {
        console.log(`redis-e2e: FLUSHDB db=${REDIS_E2E.db} → ${r}`)
        process.exit(0)
      })
      .catch((e) => {
        console.error('redis-e2e: flush 失败', e.message)
        process.exit(1)
      })
  } else {
    console.error('用法：node frontend/e2e/redis.js flush')
    process.exit(2)
  }
}
