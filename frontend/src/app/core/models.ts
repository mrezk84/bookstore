export type Role = 'CUSTOMER' | 'ADMIN';
export type OrderStatus = 'PENDING' | 'PAID' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED';

export interface User { id: number; email: string; fullName: string; role: Role }
export interface AuthResponse { accessToken: string; tokenType: string; expiresIn: number; user: User }
export interface Category { id: number; name: string }

export interface BookSummary {
  id: number;
  title: string;
  author: string;
  price: number;
  coverUrl: string | null;
  available: boolean;
  category: Category;
}

export interface Book extends BookSummary {
  isbn: string;
  description: string | null;
  stock: number;
  enabled: boolean;
}

/** `stock` solo se envía al crear. */
export interface BookRequest {
  isbn: string;
  title: string;
  author: string;
  description: string | null;
  price: number;
  stock?: number;
  coverUrl: string | null;
  categoryId: number;
  enabled?: boolean;
}

export interface CartItem {
  bookId: number;
  title: string;
  unitPrice: number;
  quantity: number;
  subtotal: number;
  stock: number;
  available: boolean;
}
export interface Cart { items: CartItem[]; total: number }

export interface OrderSummary {
  id: number;
  status: OrderStatus;
  total: number;
  createdAt: string;
  customerEmail?: string;
}
export interface OrderItem { bookId: number; title: string; unitPrice: number; quantity: number; subtotal: number }
export interface Order extends OrderSummary { shippingName: string; shippingAddress: string; items: OrderItem[] }

export interface Page<T> { content: T[]; page: number; size: number; totalElements: number; totalPages: number }

export const ORDER_STATUS_LABELS: Record<OrderStatus, string> = {
  PENDING: 'Pendiente',
  PAID: 'Pagado',
  SHIPPED: 'Enviado',
  DELIVERED: 'Entregado',
  CANCELLED: 'Cancelado',
};
