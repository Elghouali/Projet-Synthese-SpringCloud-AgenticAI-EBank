import {Component, OnInit} from '@angular/core';
import {CommonModule} from '@angular/common';
import {FormsModule} from '@angular/forms';
import {HttpClient} from '@angular/common/http';
import {firstValueFrom} from 'rxjs';
import {auth,isAdvisor} from './auth';
import {cents,decimal,inputMoney,displayMoney} from './money';

type Customer = {id:number;name:string;email:string};
type Account = {id:string;customerId:number;type:'CURRENT'|'SAVINGS';balance:string;createdAt:string};
type Operation = {id:string;operationType:string;sourceId:string;destinationId:string|null;amount:string;occurredAt:string};
type Tab = 'overview'|'customers'|'accounts'|'chat';
@Component({selector:'app-root',standalone:true,imports:[CommonModule,FormsModule],templateUrl:'./app.component.html'})
export class AppComponent implements OnInit {
 tab:Tab='overview'; customers:Customer[]=[]; accounts:Account[]=[];
 operations:Operation[]=[]; currentAccount:Account|null=null;
 customerForm={name:'',email:''};accountForm:{customerId:number|null;type:'CURRENT'|'SAVINGS';initialBalance:string}={customerId:null,type:'CURRENT',initialBalance:'1000.00'};
 operationForm:{type:'deposit'|'withdraw'|'transfer';amount:string;destination:string}={type:'deposit',amount:'100.00',destination:''};
 userMessage='';chatMessages:{role:'user'|'assistant';text:string}[]=[];
 processing=false;notice='';error='';chatLoading=false;historyLoading=false;
 private historyRequest=0;
 constructor(private http:HttpClient){}
 get advisor(){return isAdvisor();}
 logout(){void auth.logout({redirectUri:'http://localhost:4200/'});}
 ngOnInit(){void this.reload();}
 get totalBalance(){return decimal(this.accounts.reduce((a,b)=>a+cents(b.balance),0n));}
 get currentCount(){return this.accounts.filter(a=>a.type==='CURRENT').length;}
 customerName(id:number){return this.customers.find(c=>c.id===id)?.name??`Client #${id}`;}
 money(x:string){return displayMoney(x);}
 async reload(){
  this.error='';
  try{
   const [cs,as]=await Promise.all([
    firstValueFrom(this.http.get<Customer[]>('/api/customers')),
    firstValueFrom(this.http.get<Account[]>('/api/accounts'))
   ]);
   this.customers=cs;this.accounts=as;
   if(this.currentAccount){this.currentAccount=this.accounts.find(a=>a.id===this.currentAccount?.id)??null;if(!this.currentAccount){this.historyRequest++;this.operations=[];this.historyLoading=false;}}
   if(this.accountForm.customerId===null && cs.length)this.accountForm.customerId=cs[0].id;
  }catch(e){this.error='Connexion au backend impossible. Démarrez Eureka, les services et Gateway.';}
 }
 private async bankingWrite(path:string,body:unknown){
  const bytes=new TextEncoder().encode(JSON.stringify([auth.subject,path,body]));
  const hash=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',bytes)),b=>b.toString(16).padStart(2,'0')).join('');
  const slot='ebank:pending:'+hash;
  const key=sessionStorage.getItem(slot)??crypto.randomUUID();
  sessionStorage.setItem(slot,key);
  try{
   const result=await firstValueFrom(this.http.post(path,body,{headers:{'Idempotency-Key':key}}));
   sessionStorage.removeItem(slot);
   return result;
  }catch(e){
   const status=(e as {status?:number}).status;
   if(status && status>=400 && status<500 && status!==408 && status!==429)sessionStorage.removeItem(slot);
   throw e;
  }
 }
 private fail(e:unknown){
  const x=e as {error?:{detail?:string;message?:string;error?:string}};
  this.error=(e instanceof Error && !('status' in e)?e.message:'')||x?.error?.detail||x?.error?.message||x?.error?.error||'Opération échouée. Consultez les logs du service.';
 }
 async addCustomer(){if(!this.advisor||this.processing)return;this.processing=true;this.error='';this.notice='';
  try{await firstValueFrom(this.http.post('/api/customers',this.customerForm));this.customerForm={name:'',email:''};this.notice='Client créé.';await this.reload();}
  catch(e){this.fail(e);}finally{this.processing=false;}
 }
 async addAccount(){if(!this.advisor||this.processing||this.accountForm.customerId===null)return;this.processing=true;this.error='';this.notice='';
  try{await this.bankingWrite('/api/accounts',{...this.accountForm,initialBalance:inputMoney(this.accountForm.initialBalance)});this.notice='Compte créé.';await this.reload();}
  catch(e){this.fail(e);}finally{this.processing=false;}
 }
 async selectAccount(account:Account){
  const request=++this.historyRequest;
  this.currentAccount=account;this.tab='accounts';this.operations=[];this.historyLoading=true;
  this.operationForm.destination='';this.error='';
  try{
   const operations=await firstValueFrom(this.http.get<Operation[]>(`/api/accounts/${encodeURIComponent(account.id)}/operations`));
   if(request===this.historyRequest && this.currentAccount?.id===account.id)this.operations=operations;
  }catch(e){if(request===this.historyRequest)this.fail(e);}
  finally{if(request===this.historyRequest)this.historyLoading=false;}
 }
 async operate(){if(!this.advisor||!this.currentAccount||this.processing)return;this.processing=true;this.error='';this.notice='';
  const id=encodeURIComponent(this.currentAccount.id);
  const suffix=this.operationForm.type==='transfer'?'transfer':this.operationForm.type;
  try{
   const amount=inputMoney(this.operationForm.amount,true);
   const body=this.operationForm.type==='transfer'?{amount,destinationAccountId:this.operationForm.destination}:{amount};
   await this.bankingWrite(`/api/accounts/${id}/${suffix}`,body);this.notice='Opération validée.';await this.reload();if(this.currentAccount)await this.selectAccount(this.currentAccount);}
  catch(e){this.fail(e);}finally{this.processing=false;}
 }
 async sendMessage(){const message=this.userMessage.trim();if(!this.advisor||!message||this.chatLoading)return;this.userMessage='';this.chatLoading=true;this.error='';
  this.chatMessages.push({role:'user',text:message});
  try{const resp=await firstValueFrom(this.http.post<{reply:string}>('/api/chat/ask',{message}));this.chatMessages.push({role:'assistant',text:resp.reply});}
  catch(e){this.chatMessages.push({role:'assistant',text:'Chatbot indisponible. Démarrez le profil AI et configurez une nouvelle clé OpenAI.'});}
  finally{this.chatLoading=false;}
 }
 formatId(id:string){return `${id.slice(0,8)}…${id.slice(-4)}`;}
}
