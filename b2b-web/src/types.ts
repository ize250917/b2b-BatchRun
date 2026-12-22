export interface PageResult<T> {
  page: number
  size: number
  total: number
  records: T[]
}

export interface TaskRow {
  id: number
  orderNo: string
  customerId: number
  customerName?: string
  contactName?: string
  contactPhone?: string
  addressSnapshot?: string
  regionId?: number
  appointmentStart?: string
  appointmentEnd?: string
  status: string
  payStatus: string
  equivalentTotal?: number
  totalBoxes?: number
  totalWeightKg?: number
  totalVolumeM3?: number
  totalAmount?: number
  waveId?: number
  waveNo?: string
  vehicleId?: number
  plateNumber?: string
  deliveryDate?: string
  remark?: string
  cancelReason?: string
  abnormalReason?: string
  createdAt?: string
}

export interface TaskItem {
  id: number
  productId: number
  productName: string
  unitPrice?: number
  spec?: string
  quantity: number
  amount?: number
  boxWeightKg?: number
  boxVolumeM3?: number
  equivalentFactor?: number
  equivalentTotal?: number
}

export interface TaskStatusLog {
  id: number
  fromStatus?: string
  toStatus: string
  operatorId?: number
  operatorName?: string
  remark?: string
  createdAt?: string
}

export interface TaskWave {
  id: number
  waveNo: string
  status: string
  deliveryDate?: string
  vehicleId?: number
  plateNumber?: string
  driverId?: number
  driverName?: string
  orderCount?: number
  loadingRate?: number
  createdAt?: string
}

export interface TaskReview {
  id: number
  rating: number
  content?: string
  tags?: string
  createdAt?: string
}

export interface TaskDetail {
  task: TaskRow
  items: TaskItem[]
  statusLogs: TaskStatusLog[]
  wave?: TaskWave | null
  review?: TaskReview | null
}

export interface ReviewRow {
  id: number
  orderId: number
  orderNo?: string
  customerId?: number
  customerName?: string
  vehicleId?: number
  plateNumber?: string
  driverId?: number
  driverName?: string
  rating: number
  content?: string
  tags?: string
  createdAt?: string
}

export interface ReviewSummary {
  vehicleId?: number | null
  totalCount: number
  averageRating: number
  distribution: Record<string, number>
}

export interface Customer {
  id: number
  name: string
  contactName?: string
  phone: string
  regionId: number
  regionName?: string
  businessOpenTime?: string
  businessCloseTime?: string
  status: string
  hasArrears?: boolean
  remark?: string
  totalSpent?: number
}

export interface Region {
  id: number
  name: string
  depotLng?: number
  depotLat?: number
  sort?: number
  status: string
}

export interface Vehicle {
  id: number
  plateNumber: string
  loadCapacityKg?: number
  volumeCapacityM3?: number
  equivalentCapacity?: number
  regionId?: number
  regionName?: string
  defaultDriverId?: number
  driverName?: string
  status: string
}

export interface Employee {
  id: number
  name: string
  username: string
  phone?: string
  role: string
  status: string
  mustChangePassword?: boolean
}

export interface Category {
  id: number
  name: string
  parentId?: number
  sort?: number
  status: string
  productCount?: number
}

export interface Product {
  id: number
  categoryId: number
  categoryName?: string
  name: string
  barcode?: string
  unit?: string
  spec?: string
  conversionRate?: number
  minOrderQty?: number
  stepQty?: number
  boxWeightKg?: number
  boxVolumeM3?: number
  equivalentFactor?: number
  basePrice: number
  stock: number
  warningThreshold?: number
  status: string
}

export interface StockLog {
  id: number
  productId: number
  productName?: string
  beforeStock: number
  afterStock: number
  delta: number
  type: string
  reason?: string
  relatedNo?: string
  operatorName?: string
  createdAt: string
}

export interface SysConfig {
  id: number
  configKey: string
  configValue: string
  description?: string
}

export interface AuditLog {
  id: number
  operatorId?: number
  action: string
  entity?: string
  targetId?: number
  reason?: string
  createdAt: string
}
