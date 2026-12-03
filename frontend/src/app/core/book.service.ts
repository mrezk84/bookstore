import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../environments/environment';
import { toParams } from './http-params';
import { ANONYMOUS } from './interceptors';
import { Book, BookRequest, BookSummary, Page } from './models';

export interface BookFilters {
  q?: string;
  categoryId?: number | null;
  sort?: string;
  page?: number;
  enabled?: boolean | null;
}

const anonymous = () => new HttpContext().set(ANONYMOUS, true);

@Injectable({ providedIn: 'root' })
export class BookService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/books`;
  private readonly adminUrl = `${environment.apiUrl}/admin/books`;

  list(filters: BookFilters) {
    return this.http.get<Page<BookSummary>>(this.url, { params: toParams(filters), context: anonymous() });
  }

  get(id: number) {
    return this.http.get<Book>(`${this.url}/${id}`, { context: anonymous() });
  }

  adminList(filters: BookFilters) {
    return this.http.get<Page<Book>>(this.adminUrl, { params: toParams(filters) });
  }

  adminGet(id: number) {
    return this.http.get<Book>(`${this.adminUrl}/${id}`);
  }

  create(book: BookRequest) {
    return this.http.post<Book>(this.adminUrl, book);
  }

  update(id: number, book: BookRequest) {
    return this.http.put<Book>(`${this.adminUrl}/${id}`, book);
  }

  disable(id: number) {
    return this.http.delete<void>(`${this.adminUrl}/${id}`);
  }

  adjustStock(id: number, delta: number) {
    return this.http.patch<Book>(`${this.adminUrl}/${id}/stock`, { delta });
  }
}
