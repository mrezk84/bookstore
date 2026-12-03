import { Component } from '@angular/core';

export const STORE_NAME = 'Entretomos';

@Component({
  selector: 'app-logo',
  template: `<img src="logo.svg" alt="" width="32" height="32" /><span>{{ name }}</span>`,
  host: { class: 'logo' },
})
export class Logo {
  protected readonly name = STORE_NAME;
}
