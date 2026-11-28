/**
 * 真实后端请求层。
 *
 * - 统一通过 /api 前缀，由 Vite 代理转发到后端（开发期无跨域）
 * - 请求自动带 JWT（sessionStorage 里的 ygc-token）
 * - 统一解包 { code, message, data }，非 200 抛 ApiError
 * - 超时 10s，网络错误/超时/401 都有明确文案
 */

const BASE = '/api'
const TIMEOUT = 10000
const TOKEN_KEY = 'ygc-token'
const ROLE_KEY = 'ygc-role'

export class ApiError extends Error {
  constructor(message, code) {
    super(message)
    this.name = 'ApiError'
    this.code = code
  }
}

export const getToken = () => sessionStorage.getItem(TOKEN_KEY) || ''

async function request(path, { method = 'GET', body, params } = {}) {
  let url = BASE + path
  if (params) {
    const qs = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => {
      if (v !== null && v !== undefined && v !== '') qs.append(k, v)
    })
    const s = qs.toString()
    if (s) url += '?' + s
  }

  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), TIMEOUT)
  const headers = { 'Content-Type': 'application/json' }
  const token = getToken()
  if (token) headers.Authorization = 'Bearer ' + token

  let resp
  try {
    resp = await fetch(url, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: controller.signal
    })
  } catch (e) {
    if (e.name === 'AbortError') {
      throw new ApiError('请求超时（10 秒）：请检查后端(8080)与 MySQL(3306) 是否都在运行', 'TIMEOUT')
    }
    throw new ApiError('网络异常，无法连接后端服务', 'NETWORK')
  } finally {
    clearTimeout(timer)
  }

  if (resp.status === 401) {
    sessionStorage.removeItem(TOKEN_KEY)
    sessionStorage.removeItem(ROLE_KEY)
    throw new ApiError('登录已过期，请重新登录', 401)
  }

  let json
  try {
    json = await resp.json()
  } catch {
    throw new ApiError(`响应不是 JSON（HTTP ${resp.status}）`, 'BAD_JSON')
  }

  if (json.code !== 200) {
    throw new ApiError(json.message || `请求失败（${json.code}）`, json.code)
  }
  return json.data
}

/* ---------------------------------------------------------------------------
 * 数据适配：把后端 DTO 转成 MVP 组件期望的结构
 * 主要差异：salesCount → sales、productId → id、新增 emoji 占位图
 * ------------------------------------------------------------------------ */

const EMOJI_BY_CATEGORY = {
  5: '🌰',
  6: '🥜',
  7: '🥬',
  8: '🍇',
  9: '🫘',
  10: '🌻'
}

// 推荐接口不返回 categoryId，用名称兜底匹配图标
const EMOJI_BY_NAME = [
  [/南瓜子/, '🎃'],
  [/葵花籽|瓜子/, '🌻'],
  [/葡萄干/, '🍇'],
  [/枣/, '🫘'],
  [/开心果/, '🥬'],
  [/巴旦木|杏仁/, '🥜'],
  [/核桃/, '🌰'],
  [/礼盒|礼包|每日坚果/, '🎁']
]

function pickEmoji(product) {
  if (product.emoji) return product.emoji
  if (product.categoryId && EMOJI_BY_CATEGORY[product.categoryId]) return EMOJI_BY_CATEGORY[product.categoryId]
  const name = product.name || ''
  for (const [re, emoji] of EMOJI_BY_NAME) {
    if (re.test(name)) return emoji
  }
  const cid = product.categoryId || 0
  if (cid >= 5 && cid <= 7) return '🌰'
  if (cid === 8 || cid === 9) return '🍇'
  if (cid === 10) return '🌻'
  return '📦'
}

export function adaptProduct(p) {
  if (!p) return p
  return {
    ...p,
    id: p.id ?? p.productId,
    sales: p.salesCount ?? p.sales ?? 0,
    emoji: p.emoji || pickEmoji(p)
  }
}

export function adaptRecommendItem(p) {
  return {
    ...adaptProduct(p),
    id: p.productId ?? p.id,
    strategy: p.strategy,
    strategyLabel: p.strategyLabel,
    reason: p.reason
  }
}

const REVIEW_STATUS_TEXT = { 0: '待人工复核', 1: '已通过', 2: '已拒绝' }
const REVIEW_STATUS_CODE = { 待人工复核: 0, 已通过: 1, 已拒绝: 2 }

export function adaptReview(r) {
  return {
    ...r,
    status: typeof r.status === 'number' ? REVIEW_STATUS_TEXT[r.status] : r.status,
    userName: r.userName || `用户 ${r.userId}`,
    productName: r.productName || `商品 ${r.productId}`,
    createdAt: formatTime(r.createdAt)
  }
}

const LOG_OPERATOR_TEXT = { 1: '管理员', 2: '商家', 3: '买家' }

const LOG_ACTION_TEXT = {
  PRODUCT_ONLINE: '上架商品',
  PRODUCT_OFFLINE: '下架商品',
  PRODUCT_CREATE: '发布商品',
  PRODUCT_UPDATE: '编辑商品',
  PRODUCT_DELETE: '删除商品',
  PRODUCT_VIEW: '查看商品',
  ORDER_CREATE: '创建订单',
  ORDER_PAY: '支付订单',
  ORDER_CANCEL: '取消订单',
  ORDER_SHIP: '订单发货',
  ORDER_CONFIRM: '确认收货',
  REVIEW_APPROVE: '审核通过评价',
  REVIEW_REJECT: '拒绝评价',
  REVIEW_AUTO_PASS: '评价自动通过',
  REVIEW_TO_MANUAL: '评价转人工',
  REVIEW_REPLY: '商家回复评价',
  REPLY_APPROVE: '回复审核通过',
  REPLY_REJECT: '回复被拒绝',
  KEYWORD_ADD: '新增关键词',
  KEYWORD_UPDATE: '修改关键词',
  KEYWORD_DELETE: '删除关键词',
  CATEGORY_CREATE: '新增分类',
  CATEGORY_UPDATE: '修改分类',
  CATEGORY_DELETE: '删除分类',
  NOTICE_CREATE: '发布公告',
  NOTICE_UPDATE: '修改公告',
  NOTICE_DELETE: '删除公告',
  ACCOUNT_UPDATE: '账号启停',
  SHOP_UPDATE: '更新店铺',
  AFTER_SALE_APPLY: '申请售后',
  AFTER_SALE_CANCEL: '撤销售后',
  AFTER_SALE_ESCALATE: '申请平台介入',
  AFTER_SALE_HANDLE: '处理售后',
  AFTER_SALE_ARBITRATE: '售后裁定'
}

/** 把 ISO 时间转成 yyyy-MM-dd HH:mm，页面只做展示 */
export function formatTime(value) {
  if (!value) return ''
  const s = String(value).replace('T', ' ')
  return s.length >= 16 ? s.slice(0, 16) : s
}

export function adaptLog(l) {
  return {
    ...l,
    operatorType: typeof l.operatorType === 'number' ? LOG_OPERATOR_TEXT[l.operatorType] : l.operatorType,
    actionLabel: LOG_ACTION_TEXT[l.action] || l.action,
    createdAt: formatTime(l.createdAt)
  }
}

/* ---------------------------------------------------------------------------
 * 对外接口
 * ------------------------------------------------------------------------ */

export async function login({ account, password, role }) {
  const data = await request('/public/auth/login', {
    method: 'POST',
    body: { account, password, role }
  })
  return data
}

export async function registerUser(payload) {
  return request('/public/auth/register/user', { method: 'POST', body: payload })
}

export async function registerMerchant(payload) {
  return request('/public/auth/register/merchant', { method: 'POST', body: payload })
}

export async function fetchCategories() {
  const tops = await request('/public/categories')
  return tops
}

export async function fetchProducts(query = {}) {
  const { keyword, categoryId, minPrice, maxPrice, origin, sort, page = 1, size = 8, merchantId, status } = query
  // 商家端走另一个接口
  if (merchantId) {
    const res = await request('/merchant/products', { params: { keyword, status, page, size } })
    return { list: res.list.map(adaptProduct), total: res.total, page: res.page, size: res.size }
  }
  const res = await request('/user/products', {
    params: { keyword, categoryId, minPrice, maxPrice, origin, sort, page, size }
  })
  return { list: res.list.map(adaptProduct), total: res.total, page: res.page, size: res.size }
}

export async function fetchProduct(id) {
  const p = await request(`/user/products/${id}`)
  return adaptProduct(p)
}

export async function fetchRecommend({ categoryId } = {}) {
  const list = await request('/user/recommend/home', { params: { categoryId } })
  return list.map(adaptRecommendItem)
}

export async function fetchHot({ categoryId, limit = 8 } = {}) {
  const list = await request('/user/recommend/hot', { params: { categoryId, limit } })
  return list.map(adaptRecommendItem)
}

export async function recordBrowse(productId, source = 1) {
  return request(`/user/recommend/browse/${productId}`, { method: 'POST', params: { source } })
}

export async function fetchProductReviews(productId, page = 1, size = 10) {
  const res = await request('/public/reviews', { params: { productId, page, size } })
  return { list: res.list.map(adaptReview), total: res.total }
}

export async function fetchMerchantProducts({ keyword, status, page = 1, size = 8 }) {
  const res = await request('/merchant/products', { params: { keyword, status, page, size } })
  return { list: res.list.map(adaptProduct), total: res.total, page: res.page, size: res.size }
}

export async function toggleShelf(id, status) {
  return request(`/merchant/products/${id}/shelf`, { method: 'PUT', params: { status } })
}

export async function saveProduct(payload) {
  if (payload.id) {
    return request(`/merchant/products/${payload.id}`, { method: 'PUT', body: payload })
  }
  return request('/merchant/products', { method: 'POST', body: payload })
}

export async function fetchAdminReviews({ status, page = 1, size = 50 }) {
  const statusCode = status ? REVIEW_STATUS_CODE[status] : undefined
  const res = await request('/admin/reviews', { params: { status: statusCode, page, size } })
  return { list: res.list.map(adaptReview), total: res.total }
}

export async function auditReview(id, approve, remark) {
  return request(`/admin/reviews/${id}/audit`, { method: 'PUT', body: { approve, remark } })
}

export async function fetchPendingReviewCount() {
  return request('/admin/reviews/pending-count')
}

export async function fetchLogs({ action, operatorType, page = 1, size = 8 }) {
  const typeCode = operatorType === '管理员' ? 1 : operatorType === '商家' ? 2 : undefined
  const res = await request('/admin/logs', { params: { action, operatorType: typeCode, page, size } })
  return { list: res.list.map(adaptLog), total: res.total, page: res.page, size: res.size }
}

/* ---------------- 购物车 ---------------- */

export async function fetchCart() {
  const list = await request('/user/cart')
  return list.map((i) => ({
    id: i.id, // 购物车行 id，修改/删除要用
    productId: i.productId,
    name: i.productName,
    mainImage: i.mainImage,
    spec: i.spec,
    price: i.price,
    quantity: i.quantity,
    checked: i.checked === 1,
    stock: i.stock,
    subtotal: i.subtotal,
    emoji: pickEmoji({ name: i.productName })
  }))
}

export async function addCartItem(productId, quantity = 1) {
  return request('/user/cart', { method: 'POST', body: { productId, quantity } })
}

export async function updateCartItem(id, { quantity, checked }) {
  const body = {}
  if (quantity !== undefined) body.quantity = quantity
  if (checked !== undefined) body.checked = checked ? 1 : 0
  return request(`/user/cart/${id}`, { method: 'PUT', body })
}

export async function removeCartItem(id) {
  return request(`/user/cart/${id}`, { method: 'DELETE' })
}

export async function fetchCheckoutPreview() {
  return request('/user/cart/checkout-preview')
}

/* ---------------- 订单 ---------------- */

export function adaptOrder(o) {
  return {
    ...o,
    createdAt: formatTime(o.createdAt),
    items: (o.items || []).map((it) => ({
      id: it.id,
      productId: it.productId,
      name: it.productName,
      emoji: pickEmoji({ name: it.productName }),
      spec: it.spec,
      price: it.price,
      quantity: it.quantity,
      amount: it.amount,
      reviewed: it.reviewed === 1
    }))
  }
}

export async function fetchUserOrders({ status } = {}) {
  const res = await request('/user/orders', { params: { status } })
  return { list: res.list.map(adaptOrder), total: res.total }
}

export async function createOrder(payload) {
  const list = await request('/user/orders', { method: 'POST', body: payload })
  return Array.isArray(list) ? list : [list]
}

export async function payOrder(id) {
  return request(`/user/orders/${id}/pay`, { method: 'PUT' })
}

export async function cancelOrder(id, reason) {
  return request(`/user/orders/${id}/cancel`, { method: 'PUT', body: { reason } })
}

export async function confirmOrder(id) {
  return request(`/user/orders/${id}/confirm`, { method: 'PUT' })
}

export async function fetchMerchantOrders({ status } = {}) {
  const res = await request('/merchant/orders', { params: { status } })
  return { list: res.list.map(adaptOrder), total: res.total }
}

export async function shipOrder(id) {
  return request(`/merchant/orders/${id}/ship`, { method: 'PUT' })
}

/* ---------------- 商家工作台统计 ---------------- */

export async function fetchMerchantStats() {
  return request('/merchant/stats')
}

/* ---------------- 收货地址 ---------------- */

export function adaptAddress(a) {
  return {
    id: a.id,
    receiver: a.receiver,
    phone: a.phone,
    region: [a.province, a.city, a.district],
    detail: a.detail,
    isDefault: a.isDefault === 1
  }
}

function toAddressBody(payload) {
  const region = payload.region || []
  return {
    receiver: payload.receiver,
    phone: payload.phone,
    province: region[0],
    city: region[1],
    district: region[2],
    detail: payload.detail,
    isDefault: !!payload.isDefault
  }
}

export async function fetchAddresses() {
  const list = await request('/user/addresses')
  return list.map(adaptAddress)
}

export async function createAddress(payload) {
  return adaptAddress(await request('/user/addresses', { method: 'POST', body: toAddressBody(payload) }))
}

export async function updateAddress(id, payload) {
  return adaptAddress(await request(`/user/addresses/${id}`, { method: 'PUT', body: toAddressBody(payload) }))
}

export async function deleteAddress(id) {
  return request(`/user/addresses/${id}`, { method: 'DELETE' })
}

export async function setDefaultAddress(id) {
  return request(`/user/addresses/${id}/default`, { method: 'PUT' })
}

/* ---------------- 评价 ---------------- */

export async function createReview({ orderItemId, score, content }) {
  const res = await request('/user/reviews', {
    method: 'POST',
    body: { orderItemId, score, content }
  })
  return {
    review: res.review,
    hitKeywords: res.hitKeywords || [],
    // status=1 自动通过，0 待人工复核
    autoApproved: res.review?.status === 1
  }
}

/* ---------------- 关键词库（管理端） ---------------- */

export async function fetchKeywords() {
  return request('/admin/reviews/keywords')
}

/* ---------------- 商家回复审核（管理端） ---------------- */

export async function fetchAdminReplies({ status, page = 1, size = 50 } = {}) {
  const res = await request('/admin/reviews/replies', { params: { status, page, size } })
  return {
    list: res.list.map((r) => ({ ...r, createdAt: formatTime(r.createdAt) })),
    total: res.total
  }
}

export async function auditReply(id, approve, remark) {
  return request(`/admin/reviews/replies/${id}/audit`, { method: 'PUT', body: { approve, remark } })
}

export async function createKeyword(word) {
  return request('/admin/reviews/keywords', { method: 'POST', body: { word } })
}

export async function toggleKeyword(id) {
  return request(`/admin/reviews/keywords/${id}/enabled`, { method: 'PUT' })
}

export async function deleteKeyword(id) {
  return request(`/admin/reviews/keywords/${id}`, { method: 'DELETE' })
}

/* ---------------- 公告 ---------------- */

export async function fetchAdminNotices({ keyword } = {}) {
  const list = await request('/admin/notices', { params: { keyword } })
  return list.map(adaptNotice)
}

function adaptNotice(n) {
  return {
    ...n,
    statusCode: n.status,
    status: n.status === 1 ? '已发布' : '已下架',
    createdAt: formatTime(n.createdAt)
  }
}

export async function createNotice(payload) {
  return request('/admin/notices', { method: 'POST', body: payload })
}

export async function updateNotice(id, payload) {
  return request(`/admin/notices/${id}`, { method: 'PUT', body: payload })
}

export async function toggleNoticeStatus(id) {
  return request(`/admin/notices/${id}/status`, { method: 'PUT' })
}

export async function deleteNotice(id) {
  return request(`/admin/notices/${id}`, { method: 'DELETE' })
}

export async function fetchPublicNotices() {
  const list = await request('/public/notices')
  return list.map(adaptNotice)
}

/* ---------------- 分类（管理端） ---------------- */

export async function fetchAdminCategories() {
  return request('/admin/categories')
}

export async function createCategory(payload) {
  return request('/admin/categories', { method: 'POST', body: payload })
}

export async function updateCategory(id, payload) {
  return request(`/admin/categories/${id}`, { method: 'PUT', body: payload })
}

export async function toggleCategoryStatus(id) {
  return request(`/admin/categories/${id}/status`, { method: 'PUT' })
}

export async function deleteCategory(id) {
  return request(`/admin/categories/${id}`, { method: 'DELETE' })
}

/* ---------------- 账号（管理端） ---------------- */

export async function fetchAccountPage(type, { keyword, page = 1, size = 10 } = {}) {
  const res = await request('/admin/accounts', { params: { type, keyword, page, size } })
  return {
    list: res.list.map((a) => ({ ...a, createdAt: formatTime(a.createdAt) })),
    total: res.total
  }
}

export async function setAccountStatus(type, id, status) {
  return request(`/admin/accounts/${type}/${id}/status`, { method: 'PUT', params: { status } })
}

/* ---------------- 管理端订单查询 ---------------- */

export async function fetchAdminOrders({ status, keyword, page = 1, size = 10 } = {}) {
  const res = await request('/admin/orders', { params: { status, keyword, page, size } })
  return {
    list: res.list.map((o) => ({
      ...o,
      createdAt: formatTime(o.createdAt),
      items: (o.items || []).map((it) => ({ ...it }))
    })),
    total: res.total
  }
}

/* ---------------- 商家店铺信息 ---------------- */

export async function fetchMerchantShop() {
  const s = await request('/merchant/shop')
  return {
    id: s.id,
    shopName: s.shopName,
    intro: s.intro || '',
    contact: s.contact || '',
    status: s.status
  }
}

export async function updateMerchantShop(payload) {
  const s = await request('/merchant/shop', { method: 'PUT', body: payload })
  return { id: s.id, shopName: s.shopName, intro: s.intro || '', contact: s.contact || '', status: s.status }
}

/* ---------------- 商家评价管理 ---------------- */

export async function fetchMerchantReviews({ status, page = 1, size = 50 } = {}) {
  const statusCode = status ? REVIEW_STATUS_CODE[status] : undefined
  const res = await request('/merchant/reviews', { params: { status: statusCode, page, size } })
  return {
    list: res.list.map((r) => ({
      ...r,
      status: REVIEW_STATUS_TEXT[r.status] || r.status,
      replyStatus: r.replyStatus === null || r.replyStatus === undefined
        ? null
        : REVIEW_STATUS_TEXT[r.replyStatus] || String(r.replyStatus),
      createdAt: formatTime(r.createdAt)
    })),
    total: res.total
  }
}

export async function replyMerchantReview(id, content) {
  return request(`/merchant/reviews/${id}/reply`, { method: 'POST', body: { content } })
}

/* ---------------- 售后 ---------------- */

const AFTER_SALE_STATUS_TEXT = {
  0: '待商家处理',
  1: '商家已同意',
  2: '商家已拒绝',
  3: '平台介入中',
  4: '已完成',
  5: '已撤销'
}
const AFTER_SALE_TYPE_TEXT = { 1: '取消订单', 2: '退款', 3: '退货退款' }

function adaptAfterSale(a) {
  return {
    ...a,
    statusCode: a.status,
    typeCode: a.type,
    status: AFTER_SALE_STATUS_TEXT[a.status] || String(a.status),
    type: AFTER_SALE_TYPE_TEXT[a.type] || String(a.type),
    amount: a.orderAmount,
    createdAt: formatTime(a.createdAt)
  }
}

export async function applyAfterSale(payload) {
  return request('/user/after-sales', { method: 'POST', body: payload })
}

export async function fetchUserAfterSales() {
  const list = await request('/user/after-sales')
  return list.map(adaptAfterSale)
}

export async function cancelAfterSale(id) {
  return request(`/user/after-sales/${id}/cancel`, { method: 'PUT' })
}

export async function escalateAfterSale(id, reason) {
  return request(`/user/after-sales/${id}/escalate`, { method: 'PUT', body: { reason } })
}

export async function fetchMerchantAfterSales() {
  const list = await request('/merchant/after-sales')
  return list.map(adaptAfterSale)
}

export async function handleAfterSale(id, approve, remark) {
  return request(`/merchant/after-sales/${id}/handle`, { method: 'PUT', body: { approve, remark } })
}

export async function fetchAdminAfterSales(status) {
  const list = await request('/admin/after-sales', { params: { status } })
  return list.map(adaptAfterSale)
}

export async function arbitrateAfterSale(id, supportBuyer, remark) {
  return request(`/admin/after-sales/${id}/arbitrate`, { method: 'PUT', body: { supportBuyer, remark } })
}

/* ---------------- 站内消息 ---------------- */

const NOTICE_TYPE_TEXT = { 1: '订单通知', 2: '系统通知', 3: '售后通知' }

function adaptNotification(n) {
  return {
    id: n.id,
    type: NOTICE_TYPE_TEXT[n.type] || '系统通知',
    title: n.title,
    content: n.content,
    read: n.isRead === 1,
    bizId: n.bizId,
    createdAt: formatTime(n.createdAt)
  }
}

export async function fetchNotifications() {
  const list = await request('/user/notifications')
  return list.map(adaptNotification)
}

export async function fetchUnreadCount() {
  const res = await request('/user/notifications/unread-count')
  return res.count
}

export async function markNotificationRead(id) {
  return request(`/user/notifications/${id}/read`, { method: 'PUT' })
}

export async function markAllNotificationsRead() {
  return request('/user/notifications/read-all', { method: 'PUT' })
}

/* ---------------- 收藏 ---------------- */

export async function fetchProfile() {
  return request('/user/profile')
}

export async function updateProfile(payload) {
  return request('/user/profile', { method: 'PUT', body: payload })
}

export async function fetchFavorites() {
  const list = await request('/user/favorites')
  return list.map(adaptProduct)
}

export async function fetchFavoriteIds() {
  return request('/user/favorites/ids')
}

export async function addFavorite(productId) {
  return request(`/user/favorites/${productId}`, { method: 'POST' })
}

export async function removeFavorite(productId) {
  return request(`/user/favorites/${productId}`, { method: 'DELETE' })
}

/* ---------------- 平台总览统计 ---------------- */

export async function fetchAdminStats() {
  return request('/admin/stats')
}
