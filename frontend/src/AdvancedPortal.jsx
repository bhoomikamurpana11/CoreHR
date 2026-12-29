import {useEffect,useState} from 'react';
import {ClipboardList, CheckCircle2, Download, Plus, RefreshCw, Laptop, ArrowRight, Send, LockKeyhole, Sparkles, CalendarDays, Wallet, Users, ChartNoAxesCombined} from 'lucide-react';
import {api,downloadFile} from './api.js';
import {useData,PageHeader,Status,Feedback,Loading,Empty,Panel,Metric,Table,Input,Select,Textarea,money} from './Portal.jsx';

const monthNow=()=>{const d=new Date();return d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0');};
const localDate=()=>{const d=new Date();return monthNow()+'-'+String(d.getDate()).padStart(2,'0');};
const nice=v=>String(v??'—').replaceAll('_',' ');
const dateTime=v=>String(v??'—').replace('T',' ').slice(0,19);
const fmt=v=>v==null?'—':money(v);
const formValues=e=>Object.fromEntries(new FormData(e.currentTarget));

function useAction(){
  const [busy,setBusy]=useState(false),[error,setError]=useState(''),[message,setMessage]=useState('');
  async function run(fn,success=''){
    setBusy(true);setError('');setMessage('');
    try{await fn();if(success)setMessage(success);}
    catch(e){setError(e.message);}
    finally{setBusy(false);}
  }
  return {busy,error,message,run};
}

export function Lifecycle({adminMode,user}){
  const directory=useData(adminMode?'/lifecycle':null);
  const [selected,setSelected]=useState(null),[offboard,setOffboard]=useState(false),[task,setTask]=useState(null),[mode,setMode]=useState('');
  const detail=useData(adminMode?(selected?'/lifecycle/'+selected:null):'/lifecycle/me');
  const a=useAction();
  const record=detail.data?.employee, all=detail.data?.tasks||[];
  const phase=['OFFBOARDING','OFFBOARDED'].includes(record?.state)?'OFFBOARDING':'ONBOARDING';
  const tasks=all.filter(t=>t.phase===phase);
  const completed=tasks.filter(t=>t.status==='COMPLETED').length;
  const refresh=()=>{directory.reload();detail.reload();};
  function select(id){setSelected(id);setTask(null);setOffboard(false);}
  async function start(e){
    e.preventDefault();const body=formValues(e);
    await a.run(async()=>{await api('/lifecycle/'+selected+'/offboard',{method:'POST',body});setOffboard(false);refresh();},'Offboarding checklist created.');
  }
  async function submit(e){
    e.preventDefault();const body=new FormData(e.currentTarget);
    await a.run(async()=>{await api('/lifecycle/'+record.employee_id+'/tasks/'+task.id+'/submit',{method:'POST',body});setTask(null);refresh();},'Task submitted for HR verification.');
  }
  async function decide(e){
    e.preventDefault();const values=formValues(e);
    await a.run(async()=>{await api('/lifecycle/'+record.employee_id+'/tasks/'+task.id+'/decision',{method:'POST',body:{action:mode,comments:values.comments,noAssetRequired:values.noAssetRequired==='on'}});setTask(null);refresh();},mode==='RETURN'?'Task returned for correction.':'Task completed.');
  }
  function canReview(){return adminMode&&record&&record.employee_id!==user.id;}
  const isOpen=(t)=>record?.state===t.phase&&t.status!=='COMPLETED';
  return <><PageHeader title={adminMode?'Employee lifecycle':'My lifecycle'} subtitle={adminMode?'Review onboarding and guide employees through a clean exit.':'Track and submit your onboarding or handover tasks.'}><button className="secondary" onClick={refresh}><RefreshCw size={16}/>Refresh</button></PageHeader>
   <Feedback error={a.error} message={a.message}/>
   {adminMode&&<Panel title="People lifecycle"><Loading data={directory.data} error={directory.error}/>{directory.data&&(<Table headers={['Employee','Department','Lifecycle','Checklist','Actions']}>{directory.data.map(r=><tr key={r.employee_id}><td><strong>{r.name}</strong><small>#{r.employee_id}</small></td><td>{r.department}</td><td><Status value={r.state}/></td><td>{r.total_tasks? r.completed_tasks+' / '+r.total_tasks:'—'}</td><td><button className="text-button" onClick={()=>select(r.employee_id)}>Open checklist</button></td></tr>)}</Table>)}</Panel>}
   {(!adminMode||selected)&&<Loading data={detail.data} error={detail.error}/>}
   {record&&<Panel title={record.name+' · '+nice(record.state)} action={canReview()&&['ACTIVE','ONBOARDING'].includes(record.state)&&<button className="secondary" onClick={()=>setOffboard(!offboard)}>Start offboarding</button>}>
    <div className="lifecycle-progress"><div><strong>{completed} / {tasks.length} tasks</strong><span>{tasks.length?Math.round(100*completed/tasks.length):100}% complete</span></div><div className="progress-track"><div style={{width:(tasks.length?100*completed/tasks.length:100)+'%'}}/></div></div>
    {record.last_working_day&&<p className="muted">Last working day: {String(record.last_working_day).slice(0,10)} · {record.exit_reason}</p>}
    {offboard&&<form className="form-grid subform" onSubmit={start}><Input label="Last working day" type="date" name="lastWorkingDay" defaultValue={localDate()} required/><Textarea label="Exit reason" name="exitReason" maxLength={500} required/><div className="form-actions"><button className="small-primary" disabled={a.busy}>Start exit checklist</button><button type="button" className="secondary" onClick={()=>setOffboard(false)}>Cancel</button></div></form>}
    {!tasks.length?<Empty>No checklist required for this migrated or initial administrator account.</Empty>:<div className="checklist">{tasks.map((t,i)=>{
      const prior=tasks.slice(0,i).every(x=>x.status==='COMPLETED');
      return <div className="checklist-step" key={t.id}><span className={'task-number '+(t.status==='COMPLETED'?'done':'')}>{t.status==='COMPLETED'?<CheckCircle2 size={20}/>:i+1}</span><div className="task-body"><strong>{t.taskName}</strong><small>Owner: {t.ownerRole==='EMPLOYEE'?'Employee':'HR'} · Due {t.dueDate}</small>{t.comments&&<p>{t.comments}</p>}{t.completedAt&&<small>Completed by {t.completedByName} · {dateTime(t.completedAt)}</small>}{t.documentName&&<button className="text-button" onClick={()=>a.run(()=>downloadFile('/lifecycle/'+record.employee_id+'/tasks/'+t.id+'/document',t.documentName))}><Download size={14}/>{t.documentName}</button>}</div><div className="task-actions"><Status value={t.status}/>{prior&&isOpen(t)&&(!adminMode&&t.ownerRole==='EMPLOYEE'&&t.status==='PENDING'?<button className="text-button" onClick={()=>{setTask(t);setMode('SUBMIT');}}>Submit task</button>:canReview()&&(t.ownerRole==='HR'||t.status==='SUBMITTED'||(t.taskCode==='HANDOVER'&&!record.active))&&<><button className="text-button" onClick={()=>{setTask(t);setMode('COMPLETE');}}>Complete</button>{t.status==='SUBMITTED'&&<button className="text-button" onClick={()=>{setTask(t);setMode('RETURN');}}>Request correction</button>}</>)}</div></div>;
    })}</div>}
    {task&&<div className="subform"><div className="panel-heading"><h2>{mode==='SUBMIT'?'Submit':mode==='RETURN'?'Return':'Complete'} · {task.taskName}</h2><button className="text-button" onClick={()=>setTask(null)}>Cancel</button></div><form key={task.id+mode} className="form-grid" onSubmit={mode==='SUBMIT'?submit:decide}><Textarea label={mode==='RETURN'?'Reason for correction':task.taskCode==='FINAL_SETTLEMENT'?'Settlement confirmation/reference':'Comments'} name="comments" maxLength={mode==='SUBMIT'?1000:500} required={mode==='RETURN'||task.taskCode==='HANDOVER'||task.taskCode==='FINAL_SETTLEMENT'}/>{mode==='SUBMIT'&&task.taskCode==='DOCUMENT_VERIFICATION'&&<Input type="file" label="Verification document (PDF, PNG, JPEG)" name="file" accept=".pdf,.png,.jpg,.jpeg" required/>}{mode==='COMPLETE'&&task.taskCode==='ASSET_ASSIGNED'&&<label className="check-label"><input type="checkbox" name="noAssetRequired"/>No asset required (include reason in comments)</label>}<div className="form-actions"><button className="small-primary" disabled={a.busy}>Confirm</button></div></form></div>}
    {all.some(t=>t.phase!==phase)&&<details className="prior-tasks"><summary>Previous checklist history</summary><Table headers={['Task','Phase','Status','Completed by']}>{all.filter(t=>t.phase!==phase).map(t=><tr key={t.id}><td>{t.taskName}</td><td>{t.phase}</td><td><Status value={t.status}/></td><td>{t.completedByName||'—'}</td></tr>)}</Table></details>}
   </Panel>}
  </>;
}

const assetBlank={assetTag:'',assetType:'Laptop',assetName:'',conditionNote:'',status:'AVAILABLE'};
export function Assets({admin}){
  const inventory=useData('/assets'),directory=useData(admin?'/employees':null);
  const [edit,setEdit]=useState(null),[operation,setOperation]=useState(null),[history,setHistory]=useState(null),[search,setSearch]=useState(''),[filter,setFilter]=useState('');
  const a=useAction();
  const records=(inventory.data||[]).filter(x=>(!filter||x.status===filter)&&[x.assetTag,x.assetName,x.assetType,x.employeeName].some(v=>String(v||'').toLowerCase().includes(search.toLowerCase())));
  async function save(e){e.preventDefault();const body=formValues(e);await a.run(async()=>{await api('/assets'+(edit.id?'/'+edit.id:''),{method:edit.id?'PUT':'POST',body});setEdit(null);inventory.reload();},'Asset saved.');}
  async function change(e){e.preventDefault();const body=formValues(e);if(body.employeeId)body.employeeId=Number(body.employeeId);await a.run(async()=>{await api('/assets/'+operation.asset.id+'/'+operation.action,{method:'POST',body});setOperation(null);inventory.reload();},operation.action==='assign'?'Asset assigned.':'Asset returned.');}
  return <><PageHeader title={admin?'Asset inventory':'My assets'} subtitle={admin?'Assign, return and track equipment across the organization.':'Equipment currently assigned to you.'}><button className="secondary" onClick={inventory.reload}><RefreshCw size={16}/>Refresh</button>{admin&&<button className="small-primary" onClick={()=>{setEdit({...assetBlank});setOperation(null);}}><Plus size={16}/>Add asset</button>}</PageHeader>
    <Feedback error={a.error} message={a.message}/>
    {admin&&inventory.data&&<div className="metrics">{['AVAILABLE','ASSIGNED','MAINTENANCE','RETIRED'].map(s=><Metric key={s} icon={Laptop} label={nice(s)} value={inventory.data.filter(x=>x.status===s).length}/>)}</div>}
    {edit&&<Panel title={edit.id?'Edit asset':'New asset'} action={<button className="text-button" onClick={()=>setEdit(null)}>Cancel</button>}><form key={edit.id||'new'} className="form-grid" onSubmit={save}><Input label="Asset tag" name="assetTag" defaultValue={edit.assetTag} maxLength={100} required/><Select label="Type" name="assetType" defaultValue={edit.assetType}>{['Laptop','Monitor','ID Card','Keyboard','Phone','Other'].map(x=><option key={x}>{x}</option>)}</Select><Input label="Asset description" name="assetName" defaultValue={edit.assetName} maxLength={150} required/><Input label="Condition" name="conditionNote" defaultValue={edit.conditionNote} maxLength={255} required/>{edit.id&&<Select label="Status" name="status" defaultValue={edit.status}>{(edit.status==='ASSIGNED'?['ASSIGNED']:['AVAILABLE','MAINTENANCE','RETIRED']).map(x=><option key={x}>{x}</option>)}</Select>}<div className="form-actions"><button className="small-primary" disabled={a.busy}>Save asset</button></div></form></Panel>}
    {operation&&<Panel title={(operation.action==='assign'?'Assign':'Return')+' '+operation.asset.assetTag} action={<button className="text-button" onClick={()=>setOperation(null)}>Cancel</button>}><form className="form-grid" onSubmit={change}>{operation.action==='assign'?<Select label="Employee" name="employeeId" required><option value="">Choose employee</option>{(directory.data||[]).filter(e=>e.active).map(e=><option key={e.id} value={e.id}>{e.name} · {e.department}</option>)}</Select>:<Select label="Return status" name="status"><option>AVAILABLE</option><option>MAINTENANCE</option><option>RETIRED</option></Select>}<Input label="Condition" name="conditionNote" defaultValue={operation.asset.conditionNote} maxLength={255} required/><div className="form-actions"><button className="small-primary" disabled={a.busy}>Confirm {operation.action}</button></div></form></Panel>}
    {history&&<Panel title={'Asset history · '+history.asset.assetTag} action={<button className="text-button" onClick={()=>setHistory(null)}>Close</button>}><Table headers={['Action','Employee','Actor','Condition','Date']}>{history.rows.map(r=><tr key={r.id}><td>{r.action}</td><td>{r.employee_name||'—'}</td><td>{r.actor_name}</td><td>{r.condition_note}</td><td>{dateTime(r.created_at)}</td></tr>)}</Table></Panel>}
    <Panel title="Equipment"><Loading data={inventory.data} error={inventory.error}/><div className="filters"><Input label="Search assets" value={search} onChange={e=>setSearch(e.target.value)} placeholder="Tag, name, type"/>{admin&&<Select label="Status" value={filter} onChange={e=>setFilter(e.target.value)}><option value="">All statuses</option>{['AVAILABLE','ASSIGNED','MAINTENANCE','RETIRED'].map(s=><option key={s}>{s}</option>)}</Select>}</div>{inventory.data&&(records.length?<Table headers={['Tag / asset','Type','Condition','Status','Assigned employee','Assigned at',...(admin?['Actions']:[])]}>{records.map(x=><tr key={x.id}><td><strong>{x.assetTag}</strong><small>{x.assetName}</small></td><td>{x.assetType}</td><td>{x.conditionNote}</td><td><Status value={x.status}/></td><td>{x.employeeName||'—'}</td><td>{dateTime(x.assignedAt)}</td>{admin&&<td><div className="table-actions"><button className="text-button" onClick={()=>{setEdit(x);setOperation(null);}}>Edit</button>{x.status==='AVAILABLE'&&<button className="text-button" onClick={()=>{setOperation({asset:x,action:'assign'});setEdit(null);}}>Assign</button>}{x.status==='ASSIGNED'&&<button className="text-button" onClick={()=>{setOperation({asset:x,action:'return'});setEdit(null);}}>Return</button>}<button className="text-button" onClick={()=>a.run(async()=>setHistory({asset:x,rows:await api('/assets/'+x.id+'/history')}))}>History</button></div></td>}</tr>)}</Table>:<Empty>No matching assets.</Empty>)}</Panel>
  </>;
}

export function Payroll({admin}){
  const own=useData('/payroll/me'),directory=useData(admin?'/employees':null),salaries=useData(admin?'/payroll/salaries':null),runs=useData(admin?'/payroll/runs':null);
  const [month,setMonth]=useState(monthNow()),[preview,setPreview]=useState(null),[employeeId,setEmployeeId]=useState(''),[reference,setReference]=useState('');
  const a=useAction();
  const config=salaries.data?.find(s=>s.employeeId===Number(employeeId));
  async function salary(e){e.preventDefault();const body=formValues(e);await a.run(async()=>{await api('/payroll/salaries/'+employeeId,{method:'PUT',body});salaries.reload();setPreview(null);},'Salary configured.');}
  async function loadPreview(m=month){await a.run(async()=>setPreview(await api('/payroll/preview?month='+m+'-01')));}
  async function finalise(){
    if(!window.confirm('Finalise payroll for '+month+'? Calculations become read-only and eligible claims are reserved.'))return;
    await a.run(async()=>{await api('/payroll/finalise',{method:'POST',body:{month:month+'-01',previewToken:preview.previewToken}});setPreview(await api('/payroll/preview?month='+month+'-01'));runs.reload();own.reload();},'Payroll finalised. Employee payslips generated.');
  }
  async function markPaid(e){
    e.preventDefault();
    if(!window.confirm('Confirm payment was completed outside Hirearchy. This records reimbursement completion but does not transfer funds.'))return;
    await a.run(async()=>{await api('/payroll/pay',{method:'POST',body:{month:month+'-01',paymentReference:reference}});setPreview(await api('/payroll/preview?month='+month+'-01'));setReference('');runs.reload();own.reload();},'Payroll marked paid.');
  }
  const get=(r,camel,snake)=>r[camel]??r[snake];
  return <><PageHeader title={admin?'Payroll management':'My payroll'} subtitle={admin?'Configure salaries, preview, finalise and record monthly payment.':'Your finalised monthly earnings and deductions.'}><button className="secondary" onClick={()=>{own.reload();runs.reload();salaries.reload();}}><RefreshCw size={16}/>Refresh</button></PageHeader>
  <Feedback error={a.error} message={a.message}/>
  {admin&&<>
    <Panel title="Salary configuration"><Loading data={salaries.data} error={salaries.error}/><form className="form-grid" key={employeeId+'-'+(config?.baseSalary??'new')} onSubmit={salary}><Select label="Employee" value={employeeId} onChange={e=>setEmployeeId(e.target.value)} required><option value="">Choose employee</option>{(directory.data||[]).map(e=><option key={e.id} value={e.id}>{e.name} · #{e.id}</option>)}</Select><Input label="Monthly base salary (INR)" name="baseSalary" type="number" step=".01" min=".01" defaultValue={config?.baseSalary||''} required/><Input label="Monthly allowances (INR)" name="allowances" type="number" step=".01" min="0" defaultValue={config?.allowances??0} required/><Input label="Other deductions (INR)" name="otherDeductions" type="number" step=".01" min="0" defaultValue={config?.otherDeductions??0} required/><div className="form-actions"><button className="small-primary" disabled={!employeeId||a.busy}>Save salary</button></div></form><p className="muted">LOP uses the selected month's calendar days and approved unpaid leaves. Salary values are private to HR and the employee's finalised records.</p></Panel>
    <Panel title="Monthly payroll"><div className="inline-form"><Input label="Payroll month" type="month" value={month} max={monthNow()} onChange={e=>{setMonth(e.target.value);setPreview(null);}}/><button className="small-primary" disabled={a.busy||!month} onClick={()=>loadPreview()}>Generate preview</button></div>
    {preview&&<>
      <div className="payroll-summary"><Status value={preview.finalised?preview.run.status:'PREVIEW_READY'}/><strong>{preview.records.length} employee(s)</strong>{!preview.finalised&&<><strong>Net total {fmt(preview.totalNet)}</strong><span>{preview.errorCount} validation error(s)</span></>}</div>
      {preview.records.length?<Table headers={['Employee','Base','Allowances','Gross','Unpaid days','LOP','Deductions','Reimbursements','Net pay','Validation']}>{preview.records.map(r=><tr key={get(r,'employeeId','employee_id')}><td><strong>{get(r,'employeeName','employee_name')}</strong><small>#{get(r,'employeeId','employee_id')}</small></td><td>{fmt(get(r,'baseSalary','base_salary'))}</td><td>{fmt(r.allowances)}</td><td>{fmt(get(r,'grossPay','gross_pay'))}</td><td>{get(r,'unpaidDays','unpaid_days')}</td><td>{fmt(get(r,'lopDeduction','lop_deduction'))}</td><td>{fmt(get(r,'otherDeductions','other_deductions'))}</td><td>{fmt(r.reimbursements)}</td><td><strong>{fmt(get(r,'netPay','net_pay'))}</strong></td><td>{r.error?<span className="negative-text">{r.error}</span>:<Status value={preview.finalised?preview.run.status:'VALID'}/>}</td></tr>)}</Table>:<Empty>No employees eligible for the selected month.</Empty>}
      {!preview.finalised&&<button className="small-primary margin-top" disabled={a.busy||preview.errorCount>0||!preview.records.length} onClick={finalise}>Finalise & generate PDFs</button>}
      {preview.finalised&&preview.run.status==='FINALISED'&&<form className="inline-form" onSubmit={markPaid}><Input label="Payment reference" value={reference} onChange={e=>setReference(e.target.value)} maxLength={100} required/><button className="small-primary" disabled={a.busy}>Mark payroll paid</button></form>}
      {preview.finalised&&preview.run.status==='PAID'&&<p className="muted">Paid {dateTime(preview.run.paid_at)} · {preview.run.payment_reference}</p>}
    </>}</Panel>
    <Panel title="Payroll history"><Loading data={runs.data} error={runs.error}/>{runs.data&&(runs.data.length?<Table headers={['Month','Employees','Net total','Status','Action']}>{runs.data.map(r=><tr key={r.id}><td>{String(r.pay_month).slice(0,7)}</td><td>{r.employee_count}</td><td>{fmt(r.total_net)}</td><td><Status value={r.status}/></td><td><button className="text-button" onClick={()=>{const m=String(r.pay_month).slice(0,7);setMonth(m);setPreview(null);loadPreview(m);}}>View run</button></td></tr>)}</Table>:<Empty>No finalised payroll yet.</Empty>)}</Panel>
  </>}
  <Panel title="My payroll statements"><Loading data={own.data} error={own.error}/>{own.data&&(own.data.length?<Table headers={['Period','Gross pay','LOP','Deductions','Reimbursements','Net pay','Payment','Payslip']}>{own.data.map(r=><tr key={r.id}><td>{String(r.pay_month).slice(0,7)}</td><td>{fmt(r.gross_pay)}</td><td>{fmt(r.lop_deduction)}<small>{r.unpaid_days} unpaid days</small></td><td>{fmt(r.other_deductions)}</td><td>{fmt(r.reimbursements)}</td><td><strong>{fmt(r.net_pay)}</strong></td><td><Status value={r.status}/></td><td><button className="text-button" onClick={()=>a.run(()=>downloadFile('/payslips/'+r.payslip_id+'/file','payslip-'+String(r.pay_month).slice(0,7)+'.pdf'))}><Download size={16}/>PDF</button></td></tr>)}</Table>:<Empty>No finalised payroll for your account.</Empty>)}</Panel>
  </>;
}

function Bars({records,labelKey,valueKey,format=String}){
  const max=Math.max(1,...records.map(r=>Number(r[valueKey]||0)));
  return records.length?<div className="analytics-bars">{records.map((r,i)=><div key={r[labelKey]+'-'+i} className="bar-row"><span>{nice(r[labelKey])}</span><div className="bar-track"><div style={{width:(100*Number(r[valueKey]||0)/max)+'%'}}/></div><strong>{format(r[valueKey]||0)}</strong></div>)}</div>:<Empty/>;
}
export function Analytics(){
  const [from,setFrom]=useState(()=>{const d=new Date();d.setDate(1);d.setMonth(d.getMonth()-5);return d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0');});
  const [to,setTo]=useState(monthNow()),[department,setDepartment]=useState('');
  const directory=useData('/employees');
  const query=new URLSearchParams({from:from+'-01',to:to+'-01',department});
  const data=useData('/analytics?'+query);
  const result=data.data;
  return <><PageHeader title="Workforce analytics" subtitle="Live headcount, approved leave utilisation and recorded reimbursements."><button className="secondary" onClick={data.reload}><RefreshCw size={16}/>Refresh</button></PageHeader>
    <div className="analytics-filter"><Input label="From month" type="month" value={from} onChange={e=>setFrom(e.target.value)}/><Input label="To month" type="month" value={to} onChange={e=>setTo(e.target.value)}/><Select label="Department" value={department} onChange={e=>setDepartment(e.target.value)}><option value="">All departments</option>{[...new Set((directory.data||[]).map(x=>x.department))].map(x=><option key={x}>{x}</option>)}</Select></div>
    <Loading data={result} error={data.error}/>
    {result&&<><div className="metrics"><Metric icon={Users} label="Current employed headcount" value={result.headcount.reduce((n,r)=>n+Number(r.employed),0)}/><Metric icon={CalendarDays} label="Approved leave days" value={result.monthly.reduce((n,r)=>n+Number(r.approvedLeaveDays),0)}/><Metric icon={Wallet} label="Recorded reimbursements" value={money(result.monthly.reduce((n,r)=>n+Number(r.reimbursements),0))}/><Metric icon={ClipboardList} label="Active login accounts" value={result.headcount.reduce((n,r)=>n+Number(r.active_accounts),0)}/></div>
    <div className="dashboard-grid"><Panel title="Current headcount by department"><Bars records={result.headcount} labelKey="department" valueKey="employed"/></Panel><Panel title="Approved leave utilisation (days)"><Bars records={result.leaveUtilization} labelKey="leave_type" valueKey="approved_days"/></Panel><Panel title="Monthly reimbursements (payment month)"><Bars records={result.monthly} labelKey="month" valueKey="reimbursements" format={money}/></Panel><Panel title="Monthly approved leave days"><Bars records={result.monthly} labelKey="month" valueKey="approvedLeaveDays"/></Panel><Panel title="Lifecycle status"><Bars records={result.lifecycle} labelKey="state" valueKey="count"/></Panel></div>{result.unrecordedLegacyPayments>0&&<p className="muted">{result.unrecordedLegacyPayments} older reimbursed claim(s) have no recorded payment date and are excluded from time-series totals.</p>}</>}
  </>;
}

export function Delegations({admin,user}){
  const data=useData('/delegations'),candidates=useData('/delegations/candidates');
  const a=useAction();
  async function create(e){e.preventDefault();const body=formValues(e);body.delegateId=Number(body.delegateId);if(body.startsAt.length===16)body.startsAt+=':00';if(body.endsAt.length===16)body.endsAt+=':00';await a.run(async()=>{await api('/delegations',{method:'POST',body});data.reload();},'Delegation scheduled. Eligible approvals will route automatically during this window.');}
  return <><PageHeader title="Approval delegation" subtitle="Temporarily redirect manager approval responsibility without changing reporting lines."><button className="secondary" onClick={data.reload}><RefreshCw size={16}/>Refresh</button></PageHeader>
    <Feedback error={a.error} message={a.message}/>
    <Panel title="Schedule delegation"><form className="form-grid" onSubmit={create}><Select label="Delegated manager" name="delegateId" required><option value="">Choose active manager</option>{(candidates.data||[]).map(e=><option key={e.id} value={e.id}>{e.name} · {e.department}</option>)}</Select><Select label="Approval type" name="approvalType"><option value="BOTH">Leave and expense</option><option value="LEAVE">Leave only</option><option value="EXPENSE">Expense only</option></Select><Input label="Starts at (server local time)" name="startsAt" type="datetime-local" required/><Input label="Ends at (server local time)" name="endsAt" type="datetime-local" required/><div className="form-actions"><button className="small-primary" disabled={a.busy||!candidates.data?.length}>Schedule delegation</button></div></form><p className="muted">Delegates act only on eligible pending approvals within the chosen interval. The original manager resumes approval authority after expiry. HR final approval is never delegated.</p><Feedback error={candidates.error}/></Panel>
    <Panel title="Delegation schedule"><Loading data={data.data} error={data.error}/>{data.data&&(data.data.length?<Table headers={['Delegator','Delegate','Type','Starts','Ends','Status','Actions']}>{data.data.map(r=><tr key={r.id}><td>{r.delegatorName}</td><td>{r.delegateName}</td><td>{r.approvalType}</td><td>{dateTime(r.startsAt)}</td><td>{dateTime(r.endsAt)}</td><td><Status value={r.status}/></td><td>{(admin||r.delegatorId===user.id)&&['ACTIVE','SCHEDULED'].includes(r.status)&&<button className="text-button" onClick={()=>{if(window.confirm('End this delegation now?'))a.run(async()=>{await api('/delegations/'+r.id+'/revoke',{method:'POST'});data.reload();},'Delegation revoked.');}}>Revoke</button>}</td></tr>)}</Table>:<Empty>No delegations scheduled.</Empty>)}</Panel>
  </>;
}

const starterQuestions=['How many leave days do I have left?','What is my latest leave status?','Where is my latest payslip?','What is my net salary?','What is the expense reimbursement policy?','What is my claim status?'];
export function Assistant({admin,go}){
  const config=useData('/hr-assistant/config'),policy=useData('/hr-assistant/policies');
  const [question,setQuestion]=useState(''),[messages,setMessages]=useState([]),[allowAI,setAllowAI]=useState(false),[editing,setEditing]=useState(false);
  const a=useAction();
  async function ask(text){if(!text.trim()||a.busy)return;setMessages(old=>[...old,{role:'user',text}]);setQuestion('');await a.run(async()=>{const result=await api('/hr-assistant/ask',{method:'POST',body:{question:text,allowAI}});setMessages(old=>[...old,{role:'assistant',text:result.answer,source:result.source,page:result.page}]);});}
  async function save(e){e.preventDefault();const body=formValues(e);await a.run(async()=>{await api('/hr-assistant/policies',{method:'PUT',body});setEditing(false);policy.reload();},'HR policy guidance updated.');}
  return <><PageHeader title="HR assistant" subtitle="Ask about your own HR records or company policies."><span className="assistant-mode"><Sparkles size={17}/>{config.data?.aiEnabled?'AI routing available':'Local HR answers'}</span>{admin&&<button className="secondary" onClick={()=>setEditing(!editing)}>Edit HR policies</button>}</PageHeader>
    <Feedback error={a.error} message={a.message}/>
    {editing&&policy.data&&<Panel title="Company HR policy guidance"><form className="form-grid" onSubmit={save}><Textarea label="Leave policy" name="leavePolicy" defaultValue={policy.data.leavePolicy} maxLength={3000} required/><Textarea label="Expense policy" name="expensePolicy" defaultValue={policy.data.expensePolicy} maxLength={3000} required/><Textarea label="Payroll policy" name="payrollPolicy" defaultValue={policy.data.payrollPolicy} maxLength={3000} required/><div className="form-actions"><button className="small-primary" disabled={a.busy}>Save guidance</button></div></form><p className="muted">Policy text is guidance for employees; it does not override backend validation or payroll calculations.</p></Panel>}
    <Panel title="Ask Hirearchy"><div className="chat-layout"><div className="chat-history" aria-live="polite">{!messages.length&&<div className="chat-welcome"><span className="metric-icon"><Sparkles size={21}/></span><h2>How can I help?</h2><p className="muted">Ask about your leave, claims, payroll, payslips or lifecycle tasks.</p><div className="prompt-grid">{starterQuestions.map(q=><button className="secondary" key={q} onClick={()=>ask(q)}>{q}</button>)}</div></div>}{messages.map((m,i)=><div key={i} className={'chat-message '+m.role}><div className="chat-bubble">{m.text}{m.source&&<small>{m.source}</small>}{m.page&&<button className="text-button" onClick={()=>go(m.page)}>Open related page <ArrowRight size={14}/></button>}</div></div>)}{a.busy&&!editing&&<p className="muted">Checking Hirearchy records…</p>}</div>
    <form onSubmit={e=>{e.preventDefault();ask(question);}}><div className="chat-composer"><input aria-label="Ask HR assistant" placeholder="Ask a question about your HR records…" maxLength={600} value={question} onChange={e=>setQuestion(e.target.value)}/><button className="small-primary" disabled={a.busy||!question.trim()}><Send size={17}/>Send</button></div></form>
    {config.data?.aiEnabled&&<label className="check-label"><input type="checkbox" checked={allowAI} onChange={e=>setAllowAI(e.target.checked)}/>Use Gemini to understand my question. Question text is sent to the provider; HR records are never sent. Do not include confidential details.</label>}
    {!config.data?.aiEnabled&&<p className="muted">Local, record-grounded answers are available. Set HR_AI_API_KEY on the backend to enable optional Gemini intent classification.</p>}
    <div className="chat-privacy"><LockKeyhole size={15}/>Answers use only your authorised records. The assistant cannot perform approvals or retrieve other employees' private data.</div></div></Panel>
  </>;
}
