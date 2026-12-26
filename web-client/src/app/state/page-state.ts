import {Injectable} from '@angular/core';
import {Subject} from 'rxjs';

type HttpFailure = {error?: {detail?: string; message?: string; error?: string}};

@Injectable({providedIn: 'root'})
export class PageState {
  error = '';
  notice = '';
  processing = false;
  readonly refresh = new Subject<void>();

  clear(): void {
    this.error = '';
    this.notice = '';
  }

  fail(error: unknown): void {
    const local = error instanceof Error && !('status' in error) ? error.message : '';
    const body = (error as HttpFailure)?.error;
    this.error = local || body?.detail || body?.message || body?.error
      || 'Opération échouée. Consultez les logs du service.';
  }

  async run(action: () => Promise<void>): Promise<void> {
    if (this.processing) {
      return;
    }
    this.processing = true;
    this.clear();
    try {
      await action();
    } catch (error) {
      this.fail(error);
    } finally {
      this.processing = false;
    }
  }
}
