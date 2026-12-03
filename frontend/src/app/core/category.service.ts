import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../environments/environment';
import { ANONYMOUS } from './interceptors';
import { Category } from './models';

@Injectable({ providedIn: 'root' })
export class CategoryService {
  private readonly http = inject(HttpClient);
  private readonly adminUrl = `${environment.apiUrl}/admin/categories`;

  list() {
    return this.http.get<Category[]>(`${environment.apiUrl}/categories`, {
      context: new HttpContext().set(ANONYMOUS, true),
    });
  }

  create(name: string) {
    return this.http.post<Category>(this.adminUrl, { name });
  }

  rename(id: number, name: string) {
    return this.http.put<Category>(`${this.adminUrl}/${id}`, { name });
  }

  remove(id: number) {
    return this.http.delete<void>(`${this.adminUrl}/${id}`);
  }
}
