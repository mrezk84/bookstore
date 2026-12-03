import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Footer } from './shared/footer';
import { Header } from './shared/header';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Header, Footer],
  template: `
    <button type="button" class="skip-link" (click)="content.focus()">Saltar al contenido</button>
    <app-header />
    <main #content class="container" tabindex="-1"><router-outlet /></main>
    <app-footer />
  `,
})
export class App {}
