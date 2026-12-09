// Decimal-string wire contract; never parse monetary values as JS floating-point numbers.
export function cents(value:string):bigint {
  if(!/^\d+(?:\.\d{1,2})?$/.test(value)) throw new Error('Montant décimal invalide.');
  const [whole,fraction='']=value.split('.');
  return BigInt(whole)*100n+BigInt(fraction.padEnd(2,'0'));
}
export function decimal(value:bigint):string {
  return (value/100n).toString()+'.'+(value%100n).toString().padStart(2,'0');
}
export function inputMoney(value:string,positive=false):string {
  const normalized=value.trim().replace(',','.');
  if(!/^\d{1,17}(?:\.\d{1,2})?$/.test(normalized)) throw new Error('Montant invalide : 17 chiffres entiers et 2 décimales maximum.');
  const amount=cents(normalized);
  if(positive && amount===0n)throw new Error('Le montant doit être strictement positif.');
  return decimal(amount);
}
export function displayMoney(value:string):string {
  const amount=cents(value);
  return new Intl.NumberFormat('fr-MA').format(amount/100n)+','+(amount%100n).toString().padStart(2,'0')+' MAD';
}
