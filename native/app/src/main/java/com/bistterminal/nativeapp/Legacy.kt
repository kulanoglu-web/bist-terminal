package com.bistterminal.nativeapp

import org.json.JSONObject
import org.json.JSONArray
import kotlin.math.*
import java.util.Calendar
import java.util.TimeZone

internal object Legacy {
 fun avg(a:List<Double>,n:Int)=a.takeLast(n).average()
 fun dev(a:List<Double>,n:Int):Double {val s=a.takeLast(n);val m=s.average();val d=sqrt(s.map{(it-m).pow(2)}.average());return if(d==0.0)1.0 else d}
 fun z(a:List<Double>,n:Int)=(a.last()-avg(a,n))/dev(a,n)
 fun clamp(x:Double,a:Double=100.0)=x.coerceIn(-a,a)
 fun rsi(c:List<Double>,n:Int=14):List<Double> {var g=0.0;var l=0.0;return c.indices.map{i->if(i==0)Double.NaN else{val d=c[i]-c[i-1];val u=max(d,0.0);val w=max(-d,0.0);if(i<=n){g+=u/n;l+=w/n}else{g=(g*(n-1)+u)/n;l=(l*(n-1)+w)/n};if(i<n)Double.NaN else if(l==0.0)100.0 else 100-100/(1+g/l)}}}
 fun atr(d:List<Bar>,n:Int=14):Double=d.takeLast(n+1).zipWithNext{a,b->max(b.h-b.l,max(abs(b.h-a.c),abs(b.l-a.c)))}.sum()/n
 data class Band(val mean:Double,val upper:Double,val lower:Double,val width:Double)
 fun band(c:List<Double>,i:Int):Band {val s=c.subList(i-19,i+1);val m=s.average();val sd=sqrt(s.sumOf{(it-m).pow(2)}/20);return Band(m,m+2*sd,m-2*sd,4*sd/m)}
 fun completed(d:List<Bar>,now:Long=System.currentTimeMillis()):List<Bar>{
  if(d.isEmpty())return d
  val tz=TimeZone.getTimeZone("Europe/Istanbul");val a=Calendar.getInstance(tz).apply{timeInMillis=now};val b=Calendar.getInstance(tz).apply{timeInMillis=d.last().time*1000}
  val same=a.get(Calendar.YEAR)==b.get(Calendar.YEAR)&&a.get(Calendar.DAY_OF_YEAR)==b.get(Calendar.DAY_OF_YEAR)
  val wk=a.get(Calendar.DAY_OF_WEEK) in Calendar.MONDAY..Calendar.FRIDAY
  return if(same&&wk&&a.get(Calendar.HOUR_OF_DAY)*60+a.get(Calendar.MINUTE)<18*60+15)d.dropLast(1) else d
 }
 fun indicators(d:List<Bar>):Map<String,Double> {
  if(d.size<260)return emptyMap()
  val c=d.map{it.c};val h=d.map{it.h};val l=d.map{it.l};val v=d.map{it.v};val n=c.lastIndex;val p=c[n]
  val e12=ema(c,12);val e26=ema(c,26);val m=e12.zip(e26){a,b->a-b};val mh=m.zip(ema(m,9)){a,b->a-b}
  val b=band(c,n);val widths=(max(19,n-120)..n).map{band(c,it).width};val pct=widths.count{it<b.width}*100.0/widths.size
  val s50=avg(c,50);val s200=avg(c,200);val vr=avg(v,5)/avg(v,50);val at=atr(d)
  val end=d.last();val pv=(end.h+end.l+end.c)/3
  fun mx(a:List<Double>,i:Int,k:Int)=a.subList(max(0,i-k+1),i+1).maxOrNull()!!
  fun mn(a:List<Double>,i:Int,k:Int)=a.subList(max(0,i-k+1),i+1).minOrNull()!!
  fun br(k:Int)=if(c[k]>mx(h,k-1,20))1 else if(c[k]<mn(l,k-1,20))-1 else 0
  fun r(k:Int)=c[k]/c[k-1]-1
  val r60=(n-59..n).map{r(it)}; val sd60=sqrt(r60.sumOf{(it-r60.average()).pow(2)}/60)
  val up=(n-1 downTo n-10).firstOrNull{br(it)==1};val dn=(n-1 downTo n-10).firstOrNull{br(it)==-1}
  val ul=up?.let{mx(h,it-1,20)};val dl=dn?.let{mn(l,it-1,20)}
  val don=br(n);val b3=(0..2).map{br(n-it)}.firstOrNull{it!=0} ?:0
  val v20=v[n]/avg(v.subList(0,n),20).let{if(it==0.0)1.0 else it}
  fun aT(i:Int)= (i-13..i).sumOf{max(h[it]-l[it],max(abs(h[it]-c[it-1]),abs(l[it]-c[it-1])))} /14
  data class Base(val hh:Double,val kk:Double,val ok:Boolean)
  fun base(i:Int):Base {val hi=mx(h,i-1,30);val lo=mn(l,i-1,30);val kk=(hi-lo)/aT(i-1);return Base(hi,kk,kk<4.5&&c[i]>hi&&c[i]>avg(c.subList(0,i+1),50))}
  val b0=base(n);val b1=base(n-1);val hh=mx(h,n,30);val kk=(hh-mn(l,n,30))/aT(n)
  val bs=if(b0.ok)2 else if(b1.ok&&p>=b1.hh)1 else 0;val bn=bs==0&&kk<4.5&&p>=.975*hh&&p<=hh&&p>s50
  val bl=if(bs==2)b0.hh else if(bs==1)b1.hh else hh;val bk=if(bs==2)b0.kk else if(bs==1)b1.kk else kk;val stop=bl-2.5*aT(n);val nh=p/mx(c,n,252)
  fun bval(s:Boolean)=if(s)1.0 else 0.0
  val te=(p-c[n-20])/(n-19..n).sumOf{abs(c[it]-c[it-1])}
  return linkedMapOf("r" to rsi(c).last(),"h" to mh[n],"hp" to mh[n-1],"pb" to (p-b.lower)/(b.upper-b.lower),"pct" to pct,"tei" to te,"vsp" to (100-pct)/100*sign(p-b.mean),"vwe" to (p-s50)/dev(c,50)*vr,"vr" to vr,"z" to (z(c,21)+z(c,63)+z(c,250))/3,
  "s5" to avg(c,5),"s20" to avg(c,20),"s21" to avg(c,21),"s50" to s50,"s200" to s200,"p" to p,"mom" to p/c[max(0,n-250)]-1,"d1" to r(n),"at" to at,"hi" to mx(h,n,250),"lo" to mn(l,n,250),"dh" to end.h,"dl" to end.l,
  "R2" to pv+end.h-end.l,"R1" to 2*pv-end.l,"S1" to 2*pv-end.h,"S2" to pv-(end.h-end.l),"don" to don.toDouble(),"bkq" to don*min(v20,3.0),"b3" to b3.toDouble(),
  "bull" to bval(up!=null&&ul!=null&&n-up<=5&&p<ul),"bear" to bval(dn!=null&&dl!=null&&n-dn<=5&&p>dl),"held" to bval(ul!=null&&p>=ul&&don<1),"retest" to bval(ul!=null&&p>=ul&&p<=ul+.75*at),
  "h20" to mx(h,n-1,20),"l20" to mn(l,n-1,20),"h55" to mx(h,n-1,55),"l55" to mn(l,n-1,55),"vr20" to v20,"mom121" to p.let{c[n-21]/c[max(0,n-252)]-1},"nh" to nh,"sd60" to sd60,"up120" to (n-119..n).count{r(it)>0}/120.0,"d50" to (p-s50)/dev(c,50),"bbS" to bs.toDouble(),"bbN" to bval(bn),"bbL" to bl,"bbK" to bk,"bbStop" to stop,"bbRisk" to (p-stop)/p,
  "bbQ" to if(bs!=0||bn)floor(max(0.0,(4.5-bk)/4.5*40)+min(v20,2.5)/2.5*30+(if(s50>s200)15 else 0)+(if(nh>.9)15 else 0)+.5)else 0.0,"d55" to bval(p>mx(h,n-1,55)&&s50>s200&&v20>1.3))
 }
 data class Intraday(val p:Double,val dc:Double,val m1:Double,val vd:Double,val vr:Double,val r:Double,val sc:Double,val tm:Long,val gap:Double,val rp:Double)
 fun intraday(d:List<Bar>):Intraday?{
  if(d.size<60)return null
  val n=d.lastIndex;val c=d.map{it.c};val end=d[n];val day=(end.time+10800)/86400
  val ss=d.filter{(it.time+10800)/86400==day};val prev=d.lastOrNull{(it.time+10800)/86400<day}?.c ?:ss[0].o
  val v=ss.sumOf{it.v};val vw=if(v>0)ss.sumOf{(it.h+it.l+it.c)/3*it.v}/v else c[n]
  val r=rsi(c).last().let{if(it==0.0)50.0 else it};val macd=ema(c,12).zip(ema(c,26)){a,b->a-b};val hist=macd.zip(ema(macd,9)){a,b->a-b}
  val h=hist[n];val hp=hist[n-1];val orb=ss.take(2);val oh=orb.maxOf{it.h};val ol=orb.minOf{it.l};val m1=c[n]/c[max(0,n-4)]-1
  val vr=(d.takeLast(3).lastOrNull{it.v>0} ?:end).v/avg(d.map{it.v},40).let{if(it==0.0)1.0 else it}
  val path=(n-19..n).sumOf{abs(c[it]-c[it-1])};val te=if(path>0)(c[n]-c[n-20])/path else 0.0;val vd=(c[n]/vw-1)*100
  val sc=clamp((if(r<30)15.0 else if(r>75)-15.0 else (r-50)*.5)+(if(h>0){if(h>hp)15 else 6}else{if(h>hp)-6 else -15})+clamp(vd*10,20.0)+(if(c[n]>oh)15 else if(c[n]<ol)-15 else 0)+clamp(m1*100*8,20.0)+(if(vr>1.8)10*sign(m1)else 0.0)+te*20)
  val lo=ss.minOf{it.l};val hi=ss.maxOf{it.h};return Intraday(c[n],c[n]/prev-1,m1,vd,vr,r,sc,end.time,ss[0].o/prev-1,(c[n]-lo)/(hi-lo).let{if(it==0.0)1e-9 else it})
 }
 fun rankIntraday(d:Map<String,Intraday>):List<Triple<String,Intraday,Double>>{
  if(d.isEmpty())return emptyList()
  val div=max(1,d.size-1).toDouble();val gap=d.entries.sortedBy{it.value.gap}.mapIndexed{i,it->it.key to i/div}.toMap();val range=d.entries.sortedBy{it.value.rp}.mapIndexed{i,it->it.key to i/div}.toMap()
  val k=d.keys.associateWith{1-gap.getValue(it)+.4*range.getValue(it)};val a=k.values.minOrNull()!!;val b=k.values.maxOrNull()!!
  return d.map{(t,x)->Triple(t,x,(k.getValue(t)-a)/(b-a).let{if(it==0.0)1.0 else it})}.sortedByDescending{it.third}
 }
 data class Risk(val label:String,val stop:Double,val exit:Double,val pl:Double,val r5:Double,val r20:Double,val r60:Double,val days:Long,val message:String)
 fun risk(d:List<Bar>,buy:Double,date:String,model:Double,lr:Int,sg:String,now:Long=System.currentTimeMillis()):Risk?{
  val dc=completed(d,now);if(dc.size<260||buy<=0)return null
  val x=indicators(dc);val cur=d.last().c;val parser=java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT).apply{timeZone=TimeZone.getTimeZone("Europe/Istanbul");isLenient=false}
  val ts=try{(parser.parse(date)?.time ?:now)/1000}catch(_:Exception){now/1000}
  val hi=max(buy,d.filter{it.time>=ts}.maxOfOrNull{it.c} ?:buy);val tr=hi-2.5*atr(d);val n=dc.size
  fun cc(k:Int)=dc[max(0,n-k)].c
  val r5=cur/cc(5)-1;val r20=cur/cc(21)-1;val r60=cur/cc(61)-1;val sw=dc.takeLast(20).minOf{it.l};val pl=cur/buy-1;val days=max(0L,((now/1000-ts)/86400.0).roundToLong())
  val rb=(cur>x.getValue("s20")&&r5>0)||r5>.05;val b55=cur<x.getValue("l55");val b20=cur<x.getValue("l20")
  val fresh=dc.takeLast(3).any{it.c>=tr};val crash=r20<=-.4&&!(r5>.15&&cur>x.getValue("s20"))
  val udo=x.getValue("s50")<x.getValue("s200")&&cur<x.getValue("s200")&&model<=.15&&lr>60
  val newLoss=days<=45&&pl<=-.05;val pst=!rb&&pl>0&&cur<tr&&fresh;val brk=!rb&&(b55||(b20&&cur<x.getValue("s50")));val nl=!rb&&newLoss&&udo
  val amber=!pst&&!rb&&(crash||brk||nl||sg.contains("SAT")||udo);val info=rb&&pl<=-.1&&!crash
  val label=if(pst)"STOP" else if(amber)"ZAYIF" else if(info)"TOPARLANIYOR" else "TUT"
  val msg=when{pst->"Kârda, zirveden 2,5×ATR geri çekildi.";info->"Zararda, fakat kısa vadede toparlanıyor.";amber&&crash->"Son 20 seansta sert düşüş; kayıp ve likidite riski.";amber&&(nl||udo)->"Uzun vadeli düşüş trendi ve düşük model puanı.";amber&&b55->"55 günlük dip kırılımı.";amber&&brk->"20 günlük dip ve SMA50 altında.";amber->"Zayıf göreli model sinyali.";else->"Net risk tetikleyicisi yok."}
  return Risk(label,tr,sw,pl,r5,r20,r60,days,msg+" Çıkış referansı: "+fmt(sw)+". Bu bir emir değildir.")
 }
}
