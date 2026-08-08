let stocks=[];let chart;let watchSymbols=JSON.parse(localStorage.getItem('watchlist')||'null')||['RELIANCE:NSE','TCS:NSE','INFY:NSE','HDFCBANK:NSE','ICICIBANK:NSE'];
const $=id=>document.getElementById(id);
async function load(){const res=await fetch('/api/stocks?symbols='+encodeURIComponent(watchSymbols.join(',')));stocks=await res.json();render();await drawHistory(stocks[0]?.symbol);$('mode').textContent=stocks.some(s=>s.live)?'Live API':'Demo data';}
function render(){
 $('cards').innerHTML=stocks.map(s=>`<div class="card"><div class="ticker">${s.symbol}</div><div class="name">${s.name}</div><div class="price">${fmt(s.price,s.currency)}</div><div class="change ${s.change>=0?'up':'down'}">${s.change>=0?'▲':'▼'} ${Math.abs(s.change).toFixed(2)} (${Math.abs(s.changePercent).toFixed(2)}%)</div></div>`).join('');
 $('watchlist').innerHTML=stocks.map(s=>`<div class="watch"><div><strong>${s.symbol}</strong><span>${s.name}</span></div><div class="watch-right"><strong>${fmt(s.price,s.currency)}</strong><span class="${s.change>=0?'up':'down'}">${s.change>=0?'+':''}${s.changePercent.toFixed(2)}%</span></div></div>`).join('');
 $('chartSelect').innerHTML=stocks.map(s=>`<option value="${s.symbol}">${s.symbol}</option>`).join('');
 $('chartSelect').onchange=e=>drawHistory(e.target.value);
}
function fmt(v,c){return new Intl.NumberFormat(c==='INR'?'en-IN':'en-US',{style:'currency',currency:c,maximumFractionDigits:2}).format(v)}
async function drawHistory(symbol){if(!symbol)return;const data=await (await fetch('/api/history/'+encodeURIComponent(symbol))).json();$('selected').textContent=symbol+' · 30 sessions';if(chart)chart.destroy();chart=new Chart($('chart'),{type:'line',data:{labels:data.map(x=>x.time),datasets:[{data:data.map(x=>x.price),borderWidth:2,pointRadius:0,tension:.35}]},options:{responsive:true,plugins:{legend:{display:false}},scales:{x:{ticks:{color:'#66738c',maxTicksLimit:6},grid:{display:false}},y:{ticks:{color:'#66738c'},grid:{color:'#26324a'}}}}});}
$('add').onclick=()=>{let s=$('symbol').value.trim().toUpperCase();if(s&&!watchSymbols.includes(s)){watchSymbols.push(s);localStorage.setItem('watchlist',JSON.stringify(watchSymbols));$('symbol').value='';load();}};
$('symbol').addEventListener('keydown',e=>{if(e.key==='Enter')$('add').click()});$('refresh').onclick=load;load();
