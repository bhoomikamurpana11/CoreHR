import test from 'node:test';
import assert from 'node:assert/strict';
import {api,login} from '../src/api.js';
test('every mutation requests a CSRF token and sends session cookies',async()=>{
 const original=globalThis.fetch;
 const calls=[];
 globalThis.fetch=async(url,options)=>{
  calls.push([url,options]);
  if(url.endsWith('/csrf'))return Response.json({token:'test-token',headerName:'X-CSRF-TOKEN'});
  return Response.json({body:'Saved'});
 };
 try{
  await api('/employees',{method:'POST',body:{name:'Test'}});
  assert.equal(calls[0][0],'/api/auth/csrf');
  assert.equal(calls[1][1].credentials,'include');
  assert.equal(calls[1][1].headers['X-CSRF-TOKEN'],'test-token');
  assert.equal(calls[1][1].body,'{"name":"Test"}');
 }finally{globalThis.fetch=original;}
});
test('login uses Spring form authentication and fetches real account details',async()=>{
 const original=globalThis.fetch;const calls=[];
 globalThis.fetch=async(url,options)=>{
  calls.push([url,options]);
  if(url.endsWith('/csrf'))return Response.json({token:'token',headerName:'X-CSRF-TOKEN'});
  if(url.endsWith('/login'))return new Response(null,{status:200});
  return Response.json({id:1,role:'EMPLOYEE',passwordResetPending:true});
 };
 try{
  const me=await login('test@example.com','temporary');
  assert.equal(calls[1][0],'/api/auth/login');
  assert.equal(calls[1][1].body.get('email'),'test@example.com');
  assert.equal(me.passwordResetPending,true);
 }finally{globalThis.fetch=original;}
});
test('backend authorization failure is surfaced to the caller',async()=>{
 const original=globalThis.fetch;
 globalThis.fetch=async()=>Response.json({body:'Reset your temporary password first.'},{status:403});
 try{await assert.rejects(api('/dashboard'),e=>e.status===403&&e.message.includes('Reset'));}
 finally{globalThis.fetch=original;}
});
