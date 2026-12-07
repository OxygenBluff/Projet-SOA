import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { CONFIG } from './config';
import { SessionService } from './session.service';

/** Adds the access token to every backend call, unless the call brings its own Authorization header. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(CONFIG.apiBase) || req.headers.has('Authorization')) {
    return next(req);
  }
  const token = inject(SessionService).token();
  return next(token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req);
};
