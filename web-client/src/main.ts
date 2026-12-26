import { provideZoneChangeDetection } from "@angular/core";
import {bootstrapApplication} from '@angular/platform-browser';
import {provideRouter} from '@angular/router';
import {provideHttpClient,withInterceptors} from '@angular/common/http';
import {AppComponent} from './app/app.component';
import {routes} from './app/app.routes';
import {auth,bearerInterceptor} from './app/auth';

auth.init({onLoad:'login-required',pkceMethod:'S256',checkLoginIframe:false})
  .then(async loggedIn => {
    if (!loggedIn) { await auth.login(); return; }
    await bootstrapApplication(AppComponent,{providers:[provideZoneChangeDetection(),provideRouter(routes),provideHttpClient(withInterceptors([bearerInterceptor]))]});
  })
  .catch(() => {
    const root=document.querySelector('app-root');
    if(root) root.textContent='Connexion Keycloak indisponible. Vérifiez http://localhost:8180 puis actualisez la page.';
  });
