<template>
  <div class="console-page">
    <div class="toolbar">
      <el-radio-group v-model="status" size="small" @change="onSearch">
        <el-radio-button :value="''">全部</el-radio-button>
        <el-radio-button :value="0">待付款</el-radio-button>
        <el-radio-button :value="1">待发货</el-radio-button>
        <el-radio-button :value="2">待收货</el-radio-button>
        <el-radio-button :value="3">已完成</el-radio-button>
        <el-radio-button :value="4">已取消</el-radio-button>
      </el-radio-group>
      <el-input v-model="keyword" size="small" placeholder="订单号 / 收货人" clearable style="width: 220px"
        @keyup.enter="onSearch" />
      <el-button size="small" @click="onSearch">查询</el-button>
      <span class="muted" style="margin-left: auto">共 {{ total }} 笔</span>
    </div>

    <div class="card-panel">
      <AsyncBlock
        :loading="loading" :error="error"
        :empty="!loading && !error && list.length === 0"
        empty-text="没有符合条件的订单" @retry="load"
      >
        <el-table :data="list" size="small">
          <el-table-column prop="orderNo" label="订单号" width="200" />
          <el-table-column prop="shopName" label="店铺" width="150" />
          <el-table-column prop="buyerName" label="买家" width="110" />
          <el-table-column label="商品" min-width="220">
            <template #default="{ row }">
              <span class="muted small">
                {{ row.items?.[0]?.productName }}
                <template v-if="row.items?.length > 1"> 等 {{ row.items.length }} 件</template>
              </span>
            </template>
          </el-table-column>
          <el-table-column label="金额" width="110">
            <template #default="{ row }">{{ money(row.payAmount) }}</template>
          </el-table-column>
          <el-table-column prop="createdAt" label="下单时间" width="160">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80">
            <template #default="{ row }">
              <el-button text size="small" @click="openDetail(row)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pager">
          <el-pagination layout="prev, pager, next" :total="total" :page-size="size"
            :current-page="page" @current-change="onPageChange" />
        </div>
      </AsyncBlock>
    </div>

    <el-drawer v-model="drawer" title="订单详情" size="480px">
      <template v-if="current">
        <div class="row"><span class="k">订单号</span><span>{{ current.orderNo }}</span></div>
        <div class="row"><span class="k">状态</span><span>{{ statusText(current.status) }}</span></div>
        <div class="row"><span class="k">店铺</span><span>{{ current.shopName }}</span></div>
        <div class="row"><span class="k">买家</span><span>{{ current.buyerName }}</span></div>
        <div class="row"><span class="k">收货人</span><span>{{ current.receiver }} {{ current.receiverPhone }}</span></div>
        <div class="row"><span class="k">实付</span><span class="price">{{ money(current.payAmount) }}</span></div>

        <el-divider>商品明细</el-divider>
        <div v-for="it in current.items" :key="it.id" class="item">
          <div>{{ it.productName }}</div>
          <div class="muted small">{{ it.spec }} · {{ money(it.price) }} × {{ it.quantity }}</div>
          <div class="price small">{{ money(it.amount) }}</div>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import AsyncBlock from '../../components/AsyncBlock.vue'
import { fetchAdminOrders } from '../../api'
import { money } from '../../mock/config'

const status = ref('')
const keyword = ref('')
const loading = ref(false)
const error = ref('')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10

const drawer = ref(false)
const current = ref(null)

const STATUS_TEXT = { 0: '待付款', 1: '待发货', 2: '待收货', 3: '已完成', 4: '已取消', 5: '售后中' }
const statusText = (s) => STATUS_TEXT[s] || '未知'
const statusType = (s) => (s === 0 ? 'info' : s === 1 ? 'warning' : s === 2 ? 'primary' : s === 3 ? 'success' : 'danger')

function formatTime(v) {
  if (!v) return ''
  return String(v).replace('T', ' ').slice(0, 16)
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await fetchAdminOrders({
      status: status.value === '' ? null : status.value,
      keyword: keyword.value,
      page: page.value,
      size
    })
    list.value = res.list
    total.value = res.total
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

function onSearch() {
  page.value = 1
  load()
}

function onPageChange(p) {
  page.value = p
  load()
}

function openDetail(row) {
  current.value = row
  drawer.value = true
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.card-panel { background: #fff; border: 1px solid var(--ygc-border); border-radius: 12px; padding: 16px; }
.small { font-size: 12px; }
.pager { display: flex; justify-content: flex-end; margin-top: 14px; }
.row { display: flex; gap: 10px; padding: 6px 0; font-size: 14px; }
.k { width: 64px; color: var(--ygc-muted); flex: 0 0 64px; }
.item { padding: 8px 0; border-bottom: 1px dashed var(--ygc-border); }
.item:last-child { border-bottom: none; }
</style>
