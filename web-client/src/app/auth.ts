import Keycloak from 'keycloak-js';
import { HttpInterceptorFn } from '@angular/common/http';
import { from, switchMap, catchError, throwError } from 'rxjs';

export const auth = new Keycloak({url:'http://localhost:8180',realm:'ebank',clientId:'ebank-web'});
export const isAdvisor = () => auth.hasRealmRole('ADVISOR');
export const isClient = () => auth.hasRealmRole('CLIENT');
let redirecting=false;
function reconnect(){
  if(redirecting)return;
  redirecting=true;
  void auth.login().catch(()=>{redirecting=false;});
}
export const bearerInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/')) return next(request);
  return from(auth.updateToken(30)).pipe(catchError(error=>{
    reconnect();
    return throwError(()=>error);
  }),switchMap(() => {
    if (!auth.token) {reconnect();throw new Error('Session missing');}
    return next(request.clone({setHeaders:{Authorization:'Bearer '+auth.token}}));
  }));
};
