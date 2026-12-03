import { ApiError } from './api-error';
import { Cart } from './models';

/** Mensaje para errores de stock y disponibilidad, identificando el libro si se conoce. */
export function cartErrorMessage(error: ApiError, cart: Cart | null): string {
  const title = cart?.items.find((i) => i.bookId === error.bookId)?.title;
  const book = title ? `«${title}»` : 'este libro';
  switch (error.code) {
    case 'INSUFFICIENT_STOCK':
      return `No hay stock suficiente de ${book}.` +
        (error.availableStock === undefined ? '' : ` Máximo disponible: ${error.availableStock}.`);
    case 'BOOK_UNAVAILABLE':
      return `Ya no está disponible ${book}.`;
    case 'TOTAL_CHANGED':
      return 'El total cambió. Revisa el carrito antes de confirmar.';
    default:
      return error.detail;
  }
}
