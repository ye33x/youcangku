/**
 * 统一数据出口。
 *
 * 页面只从这里 import，不关心底层是真实接口还是假数据。
 * 后端没有对应接口的模块（订单、售后、公告、分类维护、账号管理、店铺、统计）
 * 在 real 模式下仍然回落到 mock，并在 UI 上标注「模拟」。
 */
import * as real from './real'
import * as mock from '../mock/api'
import * as mockAuth from '../mock/auth'
import { isReal } from './mode'

export { apiMode, setApiMode, isReal } from './mode'

/** 注册 / 入驻：real 模式写后端数据库，mock 模式写内存 */
export function registerUser(payload) {
  return isReal() ? real.registerUser(payload) : mockAuth.registerUser(payload)
}

export function registerMerchant(payload) {
  return isReal() ? real.registerMerchant(payload) : mockAuth.registerMerchant(payload)
}
export { ApiError } from './real'

/** 已对接后端：商品 */
export function fetchProducts(query = {}) {
  return isReal() ? real.fetchProducts(query) : mock.fetchProducts(query)
}

export function fetchProduct(id) {
  return isReal() ? real.fetchProduct(id) : mock.fetchProduct(id)
}

/** 已对接后端：分类树 */
export function fetchCategories() {
  return isReal() ? real.fetchCategories() : mock.fetchCategories()
}

/** 已对接后端：推荐（策略由后端决定，前端只做展示） */
export function fetchRecommend(options = {}) {
  return isReal() ? real.fetchRecommend(options) : mock.fetchRecommend(options)
}

export function fetchHot(options = {}) {
  return isReal() ? real.fetchHot(options) : mock.fetchRecommend({ hasBehavior: false, ...options })
}

export function recordBrowse(productId, source = 1) {
  return isReal() ? real.recordBrowse(productId, source) : Promise.resolve()
}

/** 已对接后端：商品评价（仅审核通过） */
export function fetchProductReviews(productId, page = 1, size = 10) {
  return isReal() ? real.fetchProductReviews(productId, page, size) : Promise.resolve({ list: [], total: 0 })
}

/** 已对接后端：管理端评价审核（需 ADMIN token） */
export function fetchAdminReviews(options = {}) {
  return isReal() ? real.fetchAdminReviews(options) : mock.fetchReviews(options)
}

export function auditReview(id, approve, remark) {
  return isReal() ? real.auditReview(id, approve, remark) : Promise.resolve()
}

/** 已对接后端：管理端操作日志 */
export function fetchLogs(options = {}) {
  return isReal() ? real.fetchLogs(options) : mock.fetchLogs(options)
}

/** 已对接后端：商家商品管理 */
export function fetchMerchantProducts(options = {}) {
  return isReal() ? real.fetchMerchantProducts(options) : mock.fetchProducts({ ...options, includeOffline: true })
}

export function toggleShelf(id, status) {
  return isReal() ? real.toggleShelf(id, status) : Promise.resolve()
}

export function saveProduct(payload) {
  return isReal() ? real.saveProduct(payload) : Promise.resolve()
}

/** 已对接后端：购物车（mock 模式下由 store 本地维护） */
export function fetchCart() {
  return isReal() ? real.fetchCart() : Promise.resolve([])
}

export function addCartItem(productId, quantity = 1) {
  return isReal() ? real.addCartItem(productId, quantity) : Promise.resolve()
}

export function updateCartItem(id, payload) {
  return isReal() ? real.updateCartItem(id, payload) : Promise.resolve()
}

export function removeCartItem(id) {
  return isReal() ? real.removeCartItem(id) : Promise.resolve()
}

export function fetchCheckoutPreview() {
  return isReal() ? real.fetchCheckoutPreview() : Promise.resolve(0)
}

/** 已对接后端：订单 */
export function fetchUserOrders(options = {}) {
  return isReal() ? real.fetchUserOrders(options) : mock.fetchOrders({ userId: 1, ...options })
}

export function createOrder(payload) {
  return isReal() ? real.createOrder(payload) : Promise.resolve([])
}

export function payOrder(id) {
  return isReal() ? real.payOrder(id) : Promise.resolve()
}

export function cancelOrder(id, reason) {
  return isReal() ? real.cancelOrder(id, reason) : Promise.resolve()
}

export function confirmOrder(id) {
  return isReal() ? real.confirmOrder(id) : Promise.resolve()
}

export function fetchMerchantOrders(options = {}) {
  return isReal() ? real.fetchMerchantOrders(options) : mock.fetchOrders({ merchantId: 1, ...options })
}

export function shipOrder(id) {
  return isReal() ? real.shipOrder(id) : Promise.resolve()
}

/** 已对接后端：商家工作台统计 */
export function fetchMerchantStats() {
  return isReal() ? real.fetchMerchantStats() : Promise.resolve(null)
}

/** 已对接后端：收货地址（mock 模式下由 store 本地维护） */
export function fetchAddresses() {
  return isReal() ? real.fetchAddresses() : Promise.resolve([])
}

export function createAddress(payload) {
  return real.createAddress(payload)
}

export function updateAddress(id, payload) {
  return real.updateAddress(id, payload)
}

export function deleteAddress(id) {
  return real.deleteAddress(id)
}

export function setDefaultAddress(id) {
  return real.setDefaultAddress(id)
}

/** 已对接后端：评价提交（命中关键词转人工复核） */
export function createReview(payload) {
  return isReal() ? real.createReview(payload) : Promise.resolve({ autoApproved: true, hitKeywords: [] })
}

/** 已对接后端：关键词库管理（管理端） */
export function fetchKeywords() {
  return isReal() ? real.fetchKeywords() : Promise.resolve([])
}

/** 已对接后端：商家回复审核（管理端） */
export function fetchAdminReplies(options = {}) {
  return isReal() ? real.fetchAdminReplies(options) : Promise.resolve({ list: [] })
}

export function auditReply(id, approve, remark) {
  return real.auditReply(id, approve, remark)
}

export function createKeyword(word) {
  return real.createKeyword(word)
}

export function toggleKeyword(id) {
  return real.toggleKeyword(id)
}

export function deleteKeyword(id) {
  return real.deleteKeyword(id)
}

/* ---------------- 公告 ---------------- */

export function fetchAdminNotices(options = {}) {
  return isReal() ? real.fetchAdminNotices(options) : mock.fetchNotices(options)
}

export function createNotice(payload) {
  return real.createNotice(payload)
}

export function updateNotice(id, payload) {
  return real.updateNotice(id, payload)
}

export function toggleNoticeStatus(id) {
  return real.toggleNoticeStatus(id)
}

export function deleteNotice(id) {
  return real.deleteNotice(id)
}

/** 用户端公告：只含已发布 */
export function fetchPublicNotices() {
  return isReal() ? real.fetchPublicNotices() : mock.fetchNotices({})
}

/* ---------------- 分类 ---------------- */

export function fetchAdminCategories() {
  return isReal() ? real.fetchAdminCategories() : mock.fetchCategories()
}

export function createCategory(payload) {
  return real.createCategory(payload)
}

export function updateCategory(id, payload) {
  return real.updateCategory(id, payload)
}

export function toggleCategoryStatus(id) {
  return real.toggleCategoryStatus(id)
}

export function deleteCategory(id) {
  return real.deleteCategory(id)
}

/* ---------------- 账号 ---------------- */

export function fetchAccountPage(type, options = {}) {
  return isReal()
    ? real.fetchAccountPage(type, options)
    : mock.fetchAccounts({ type: type === 'MERCHANT' ? 'merchant' : 'user', ...options })
}

export function setAccountStatus(type, id, status) {
  return isReal() ? real.setAccountStatus(type, id, status) : Promise.resolve()
}

/** 已对接后端：管理端订单查询 */
export function fetchAdminOrders(options = {}) {
  return isReal() ? real.fetchAdminOrders(options) : Promise.resolve({ list: [], total: 0 })
}

/** 已对接后端：商家店铺信息 */
export function fetchMerchantShop() {
  return isReal() ? real.fetchMerchantShop() : Promise.resolve(null)
}

export function updateMerchantShop(payload) {
  return real.updateMerchantShop(payload)
}

/** 已对接后端：商家评价管理 */
export function fetchMerchantReviews(options = {}) {
  return isReal() ? real.fetchMerchantReviews(options) : mock.fetchReviews(options)
}

export function replyMerchantReview(id, content) {
  return real.replyMerchantReview(id, content)
}

/* ---------------- 售后 ---------------- */

export function applyAfterSale(payload) {
  return isReal() ? real.applyAfterSale(payload) : Promise.resolve()
}

export function fetchUserAfterSales() {
  return isReal() ? real.fetchUserAfterSales() : Promise.resolve([])
}

export function cancelAfterSale(id) {
  return real.cancelAfterSale(id)
}

export function escalateAfterSale(id, reason) {
  return real.escalateAfterSale(id, reason)
}

export function fetchMerchantAfterSales() {
  return isReal() ? real.fetchMerchantAfterSales() : mock.fetchAfterSales()
}

export function handleAfterSale(id, approve, remark) {
  return real.handleAfterSale(id, approve, remark)
}

export function fetchAdminAfterSales(status) {
  return isReal() ? real.fetchAdminAfterSales(status) : Promise.resolve([])
}

export function arbitrateAfterSale(id, supportBuyer, remark) {
  return real.arbitrateAfterSale(id, supportBuyer, remark)
}

/** 已对接后端：站内消息 */
export function fetchNotifications() {
  return isReal() ? real.fetchNotifications() : Promise.resolve([])
}

export function fetchUnreadCount() {
  return isReal() ? real.fetchUnreadCount() : Promise.resolve(0)
}

export function markNotificationRead(id) {
  return real.markNotificationRead(id)
}

export function markAllNotificationsRead() {
  return real.markAllNotificationsRead()
}

/** 已对接后端：收藏 */
export function fetchProfile() {
  return isReal() ? real.fetchProfile() : Promise.resolve(null)
}

export function updateProfile(payload) {
  return isReal() ? real.updateProfile(payload) : Promise.resolve(null)
}
export function fetchFavorites() {
  return isReal() ? real.fetchFavorites() : Promise.resolve([])
}

export function fetchFavoriteIds() {
  return isReal() ? real.fetchFavoriteIds() : Promise.resolve([])
}

export function addFavorite(productId) {
  return real.addFavorite(productId)
}

export function removeFavorite(productId) {
  return real.removeFavorite(productId)
}

/** 已对接后端：平台总览统计 */
export function fetchAdminStats() {
  return isReal() ? real.fetchAdminStats() : Promise.resolve(null)
}

/* ---------------- 后端暂无接口，real 模式下也走 mock ---------------- */

export const fetchOrders = mock.fetchOrders
export const fetchReviews = mock.fetchReviews
export const fetchAfterSales = mock.fetchAfterSales
export const fetchNotices = mock.fetchNotices
export const fetchAccounts = mock.fetchAccounts
export const fetchStats = mock.fetchStats
