import {HttpClient} from '@angular/common/http';
import {Injectable, inject} from '@angular/core';
import {firstValueFrom} from 'rxjs';

export type Customer = {id: number; name: string; email: string};
export type NewCustomer = {name: string; email: string};

@Injectable({providedIn: 'root'})
export class CustomerApi {
  private readonly http = inject(HttpClient);

  list(): Promise<Customer[]> {
    return firstValueFrom(this.http.get<Customer[]>('/api/customers'));
  }

  create(customer: NewCustomer): Promise<Customer> {
    return firstValueFrom(this.http.post<Customer>('/api/customers', customer));
  }
}
