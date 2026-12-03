import { Component } from '@angular/core';
import { Logo } from './logo';

@Component({
  selector: 'app-footer',
  imports: [Logo],
  template: `
    <footer class="footer">
      <app-logo />
      <p>Librería en línea. El pago es simulado: no se cobra dinero.</p>
    </footer>
  `,
})
export class Footer {}
