<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">购物车</h2>
        <div class="page-sub">
          共 {{ items.length }} 种商品，已选 {{ checkedCount }} 种
          <el-tag v-if="real" size="small" type="success" style="margin-left: 8px">来自后端</el-tag>
        </div>
      </div>
      <el-button v-if="items.length" text type="danger" @click="onClear">清空购物车</el-button>
    </div>

    <AsyncBlock :loading="loading" :error="error" :empty="false" :rows="3" @retry="load">
      <el-empty v-if="items.length === 0" description="购物车还是空的，去挑几样干果吧">
        <el-button type="primary" @click="$router.push('/user/products')">去逛逛</el-button>
      </el-empty>

      <template v-else>
        <div class="card list">
          <div class="list-head">
            <el-checkbox :model-value="allChecked" @change="onCheckAll">全选</el-checkbox>
            <span class="col-name">商品</span>
            <span class="col-price">单价</span>
            <span class="col-qty">数量</span>
            <span class="col-sub">小计</span>
            <span class="col-op">操作</span>
          </div>

          <div v-for="it in items" :key="it.id" class="row">
            <el-checkbox :model-value="it.checked" @change="(v) => onToggle(it, v)" />
            <div class="col-name product" @click="$router.push('/user/product/' + it.productId)">
              <div class="mini-thumb">{{ it.emoji }}</div>
              <div>
                <div class="pname">{{ it.name }}</div>
                <div class="muted small">{{ it.spec }} · {{ it.originPlace }}</div>
              </div>
            </div>
            <span class="col-price">{{ money(it.price) }}</span>
            <span class="col-qty">
              <el-input-number :model-value="it.quantity" :min="1" :max="Math.max(it.stock || 99, 1)" size="small"
                @change="(v) => onQty(it, v)" />
            </span>
            <span class="col-sub price">{{ money(it.price * it.quantity) }}</span>
            <span class="col-op">
              <el-popconfirm title="确认从购物车移除这件商品？" @confirm="onRemove(it)">
                <template #reference>
                  <el-button text type="danger" size="small">移除</el-button>
                </template>
              </el-popconfirm>
            </span>
          </div>
        </div>

        <div class="settle card">
          <div class="left">
            <el-checkbox :model-value="allChecked" @change="onCheckAll">全选</el-checkbox>
            <span class="muted">已选 {{ checkedCount }} 件</span>
          </div>
          <div class="right">
            <span class="muted">合计：</span>
            <span class="price total">{{ money(totalAmount) }}</span>
            <el-button type="primary" size="large" :disabled="checkedCount === 0" @click="onCheckout">
              去结算
            </el-button>
          </div>
        </div>
      </template>
    </AsyncBlock>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AsyncBlock from '../../components/AsyncBlock.vue'
import { fetchCart, updateCartItem, removeCartItem, isReal } from '../../api'
import { money } from '../../mock/config'
import { products } from '../../mock/db'
import store from '../../store'

const router = useRouter()
const real = isReal()

const rows = ref([])
const loading = ref(false)
const error = ref('')

/** mock 模式下从本地 store 拼出同样结构的行 */
function mockRows() {
  return store.state.cart
    .map((c) => {
      const p = products.find((x) => x.id === c.productId)
      if (!p) return null
      return {
        id: c.productId,
        productId: p.id,
        name: p.name,
        emoji: p.emoji,
        spec: p.spec,
        originPlace: p.originPlace,
        price: p.price,
        quantity: c.quantity,
        checked: c.checked,
        stock: p.stock
      }
    })
    .filter(Boolean)
}

const items = computed(() => (real ? rows.value : mockRows()))
const allChecked = computed(() => items.value.length > 0 && items.value.every((i) => i.checked))
const checkedCount = computed(() => items.value.filter((i) => i.checked).length)
const totalAmount = computed(() =>
  items.value.filter((i) => i.checked).reduce((s, i) => s + i.price * i.quantity, 0)
)

async function load() {
  if (!real) return
  loading.value = true
  error.value = ''
  try {
    rows.value = await fetchCart()
    store.refreshCart()
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

async function onToggle(it, checked) {
  if (real) {
    try {
      await updateCartItem(it.id, { checked })
      it.checked = checked
    } catch (e) {
      ElMessage.error(e.message)
    }
  } else {
    store.toggleCartChecked(it.productId, checked)
  }
}

async function onQty(it, quantity) {
  if (real) {
    try {
      await updateCartItem(it.id, { quantity })
      it.quantity = quantity
    } catch (e) {
      ElMessage.error(e.message)
    }
  } else {
    store.updateCartQuantity(it.productId, quantity)
  }
}

function onCheckAll(checked) {
  if (real) {
    items.value.forEach((i) => onToggle(i, checked))
  } else {
    store.state.cart.forEach((c) => (c.checked = checked))
  }
}

async function onRemove(it) {
  try {
    if (real) {
      await removeCartItem(it.id)
      rows.value = rows.value.filter((r) => r.id !== it.id)
      store.refreshCart()
    } else {
      store.removeFromCart(it.productId)
      store.state.cart = store.state.cart.filter((c) => c.productId !== it.productId)
    }
    ElMessage.success('已移除：' + it.name)
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function onClear() {
  try {
    if (real) {
      for (const row of [...items.value]) {
        await removeCartItem(row.id)
      }
      rows.value = []
      store.refreshCart()
    } else {
      store.state.cart.splice(0, store.state.cart.length)
    }
    ElMessage.success('购物车已清空')
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function onCheckout() {
  router.push('/user/checkout')
}

onMounted(load)
</script>

<style scoped>
.list { padding: 0; overflow: hidden; }
.list-head, .row { display: grid; grid-template-columns: 40px 1fr 110px 150px 120px 80px; align-items: center; gap: 10px; padding: 14px 18px; }
.list-head { background: #faf7f2; font-size: 13px; color: var(--ygc-muted); border-bottom: 1px solid var(--ygc-border); }
.row + .row { border-top: 1px solid var(--ygc-border); }
.product { display: flex; align-items: center; gap: 12px; cursor: pointer; }
.mini-thumb { width: 56px; height: 56px; flex: 0 0 56px; border-radius: 8px; background: linear-gradient(135deg, #fde68a, #fbbf24); display: flex; align-items: center; justify-content: center; font-size: 26px; }
.pname { font-size: 14px; }
.small { font-size: 12px; }
.col-sub.price { font-size: 15px; }
.settle { margin-top: 16px; display: flex; align-items: center; justify-content: space-between; position: sticky; bottom: 16px; }
.left, .right { display: flex; align-items: center; gap: 12px; }
.total { font-size: 24px; }
</style>
