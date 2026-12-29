import { useState, useEffect } from 'react';
import { ArrowRight, Building2, Mail, LockKeyhole, ShieldCheck, Check, LoaderCircle, LogOut, LayoutDashboard, Users, Network, CalendarDays, Wallet, Bell, FileText, ScrollText, UserRound, ClipboardList, Laptop, Calculator, ChartNoAxesCombined, MessageCircle, UsersRound } from 'lucide-react';
import { api, login, registerCompany, validateCompany } from './api.js';
import { Dashboard, Employees, OrganizationChart, Workflows, Notifications, Audit, Payslips, Profile } from './Portal.jsx';
import { Lifecycle, Assets, Payroll, Analytics, Delegations, Assistant } from './AdvancedPortal.jsx';

export function Brand() {
  return <div className="brand" aria-label="Hirearchy"><span className="brand-mark" aria-hidden="true"><span/><span/><span/><span/></span><span>hire<span className="brand-accent">archy.</span></span></div>;
}
export function Notice({error, message}) {
  return error ? <div className="request-error" role="alert">{error}</div> : message ? <div className="success-note" role="status">{message}</div> : null;
}
function AuthField({label,icon:Icon,...props}) {
  return <label className="field"><span>{label}</span><span className="input-wrap"><Icon size={18}/><input {...props} required/></span></label>;
}
function AuthScreen({user,onLogin,onLogout}) {
  const [mode,setMode]=useState('register');
  const [name,setName]=useState(''),[adminName,setAdminName]=useState(''),[email,setEmail]=useState('');
  const [password,setPassword]=useState(''),[next,setNext]=useState(''),[confirm,setConfirm]=useState('');
  const [error,setError]=useState(''),[message,setMessage]=useState(''),[busy,setBusy]=useState(false);
  const pending=user?.passwordResetPending;
  const register=!pending&&mode==='register';
  async function submit(e){
    e.preventDefault();setError('');setMessage('');setBusy(true);
    try {
      if(pending){
        if(next!==confirm)throw new Error('New passwords do not match.');
        await api('/auth/reset-password',{method:'POST',body:{currentPassword:password,newPassword:next}});
        // Reset revokes existing sessions. Sign in again with the verified new password.
        onLogin(await login(user.email,next));setPassword('');setNext('');setConfirm('');
      }else if(register){
        const errors=validateCompany({name,email});
        if(Object.keys(errors).length)throw new Error(Object.values(errors)[0]);
        await registerCompany({name,adminName,email});
        setMode('login');setMessage('Organization registered. Check your email for your temporary password.');
      }else {onLogin(await login(email,password));setPassword('');}
    }catch(e){setError(e.message);}finally{setBusy(false);}
  }
  function switchMode(){setMode(register?'login':'register');setMessage('');setError('');setPassword('');}
  return <main className="page"><aside className="intro"><Brand/><div className="intro-content"><div className="intro-line"/><h1>People first.<br/>Work better<span className="accent">.</span></h1><p>Manage your people, processes and workplace in one connected portal.</p></div><div className="artwork" aria-hidden="true"><div className="orb orb-one"/><div className="orb orb-two"/><div className="orb orb-three"/><div className="art-grid"/></div><footer className="intro-footer">Hirearchy · People operations</footer></aside>
  <section className="workspace"><div className="mobile-brand"><Brand/></div><div className="registration">
    <header className="form-header"><span className="form-icon">{pending?<LockKeyhole/>:register?<Building2/>:<ShieldCheck/>}</span><h2>{pending?'Activate your account':register?'Register your company':'Welcome back'}</h2><p className="subtitle">{pending?'Set a new password before accessing your dashboard.':register?'Create your organization and its initial Super Admin account.':'Sign in using the email and password provided by your organization.'}</p></header>
    <form onSubmit={submit}>
      {register&&<><AuthField label="Company name" icon={Building2} value={name} maxLength={255} onChange={e=>setName(e.target.value)}/><AuthField label="Administrator name" icon={UserRound} value={adminName} maxLength={255} onChange={e=>setAdminName(e.target.value)}/></>}
      {!pending&&<AuthField label="Work email" icon={Mail} type="email" value={email} maxLength={255} autoComplete="email" onChange={e=>setEmail(e.target.value)}/>}
      {!register&&<AuthField label={pending?'Temporary password':'Password'} icon={LockKeyhole} type="password" value={password} autoComplete="current-password" onChange={e=>setPassword(e.target.value)}/>}
      {pending&&<><AuthField label="New password (12+ characters)" icon={LockKeyhole} type="password" minLength={12} maxLength={72} value={next} autoComplete="new-password" onChange={e=>setNext(e.target.value)}/><AuthField label="Confirm password" icon={LockKeyhole} type="password" value={confirm} autoComplete="new-password" onChange={e=>setConfirm(e.target.value)}/></>}
      <Notice error={error} message={message}/>
      <button className="primary" disabled={busy}>{busy?<LoaderCircle className="spin"/>:pending?'Activate account':register?'Register company':'Sign in'}{!busy&&<ArrowRight size={18}/>}</button>
    </form>
    {pending?<div className="auth-links"><button className="text-button" onClick={async()=>{try{await api('/auth/reset-reminder',{method:'POST'});setMessage('Reminder email sent.');setError('');}catch(e){setError(e.message);}}}>Send reset reminder</button><button className="text-button" onClick={onLogout}>Sign out</button></div>:<div className="auth-links">{register?'Already registered?':'New organization?'} <button className="text-button" onClick={switchMode}>{register?'Sign in':'Register company'}</button></div>}
  </div><footer className="workspace-footer">Hirearchy · Secure access</footer></section></main>;
}
const items=[
  ['dashboard','Overview',LayoutDashboard],['profile','My profile',UserRound],['employees','Employees',Users,'team'],['organization','Organization chart',Network,'admin'],
  ['leaves','Leave management',CalendarDays],['expenses','Expense claims',Wallet],['delegations','Approval delegation',UsersRound,'team'],
  ['lifecycle','Employee lifecycle',ClipboardList,'admin'],['my-lifecycle','My lifecycle',ClipboardList],['assets','Assets',Laptop],['payroll','Payroll',Calculator],['payslips','Payslips',FileText],
  ['analytics','Workforce analytics',ChartNoAxesCombined,'admin'],['assistant','HR assistant',MessageCircle],['notifications','Notifications',Bell],['audit','Audit trail',ScrollText,'admin']
];
export default function App(){
  const [user,setUser]=useState(null),[loading,setLoading]=useState(true),[page,setPage]=useState('dashboard'),[error,setError]=useState('');
  useEffect(()=>{
    api('/auth/me').then(setUser).catch(e=>{if(e.status!==401)setError(e.message);}).finally(()=>setLoading(false));
    const expired=()=>{setUser(null);setError('Session expired. Sign in again.');};
    window.addEventListener('corehr-session-expired',expired);
    return()=>window.removeEventListener('corehr-session-expired',expired);
  },[]);
  function onLogin(u){setUser(u);setPage('dashboard');setError('');}
  async function logout(){try{await api('/auth/logout',{method:'POST'});}catch(e){setError(e.message);return;}setUser(null);setPage('dashboard');}
  if(loading)return <main className="loading"><LoaderCircle className="spin"/> Checking session…</main>;
  if(!user||user.passwordResetPending)return <><AuthScreen key={user?.id||'guest'} user={user} onLogin={onLogin} onLogout={logout}/>{error&&<div className="floating-error">{error}</div>}</>;
  const admin=['SUPER_ADMIN','HR'].includes(user.role),team=admin||user.role==='MANAGER';
  const nav=items.filter(i=>!i[3]||(i[3]==='admin'?admin:team));
  const title=nav.find(i=>i[0]===page)?.[1]||'Overview';
  const views={
    dashboard:<Dashboard user={user} admin={admin} team={team} go={setPage}/>,
    profile:<Profile user={user}/>,employees:<Employees user={user} admin={admin}/>,organization:<OrganizationChart/>,
    leaves:<Workflows kind="leaves" user={user} admin={admin} team={team}/>,expenses:<Workflows kind="expenses" user={user} admin={admin} team={team}/>,
    notifications:<Notifications/>,payslips:<Payslips admin={admin}/>,audit:<Audit/>,
    lifecycle:<Lifecycle adminMode={true} user={user}/>,'my-lifecycle':<Lifecycle adminMode={false} user={user}/>,
    assets:<Assets admin={admin}/>,payroll:<Payroll admin={admin}/>,analytics:<Analytics/>,delegations:<Delegations admin={admin} user={user}/>,assistant:<Assistant admin={admin} go={setPage}/>
  };
  return <div className="portal">
    <aside className="sidebar"><Brand/><div className="org-label"><Building2 size={17}/><span>{user.companyName}</span></div><nav>{nav.map(([id,label,Icon])=><button key={id} className={page===id?'nav-item selected':'nav-item'} onClick={()=>setPage(id)}><Icon size={19}/>{label}</button>)}</nav>
    <div className="sidebar-bottom"><div className="identity"><span className="avatar">{user.name.slice(0,2).toUpperCase()}</span><div><strong>{user.name}</strong><small>{user.role.replaceAll('_',' ')}</small></div></div><button className="nav-item" onClick={logout}><LogOut size={18}/>Sign out</button></div></aside>
    <main className="portal-main"><header className="topbar"><span>{user.companyName} / {title}</span><button className="icon-button" aria-label="Notifications" onClick={()=>setPage('notifications')}><Bell size={20}/></button></header><section className="portal-content" key={page}><Notice error={error}/>{views[page]||views.dashboard}</section></main>
  </div>;
}
