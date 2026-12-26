import {inject} from '@angular/core';
import {CanActivateFn, Router} from '@angular/router';
import {isAdvisor} from './auth';

export const advisorGuard: CanActivateFn = () => isAdvisor() || inject(Router).createUrlTree(['/']);
