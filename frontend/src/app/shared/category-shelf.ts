import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Category } from '../core/models';
import { COVER_COLORS } from './book-cover';

const HEIGHTS = [250, 226, 264, 204, 238, 256];
const WIDTHS = [64, 76, 60, 58, 46, 70];

/** Estantería en la que cada lomo es una categoría. */
@Component({
  selector: 'app-category-shelf',
  imports: [RouterLink],
  host: { class: 'category-shelf' },
  template: `
    <ul aria-label="Secciones">
      @for (category of categories(); track category.id) {
        <li>
          <a routerLink="/" [queryParams]="{ categoryId: category.id }" [title]="category.name"
             [style.background-color]="colors[category.id % colors.length]"
             [style.height.px]="heights[$index % heights.length]" [style.width.px]="widths[$index % widths.length]">
            <span>{{ category.name }}</span>
          </a>
        </li>
      }
    </ul>
  `,
})
export class CategoryShelf {
  readonly categories = input.required<Category[]>();
  protected readonly colors = COVER_COLORS;
  protected readonly heights = HEIGHTS;
  protected readonly widths = WIDTHS;
}
