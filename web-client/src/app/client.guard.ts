import {inject} from '@angular/core';
import {CanActivateFn, Router} from '@angular/router';
import {isClient} from './auth';

export const clientGuard: CanActivateFn = () => isClient() || inject(Router).createUrlTree(['/']);
