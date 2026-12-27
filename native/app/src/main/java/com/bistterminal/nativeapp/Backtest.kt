package com.bistterminal.nativeapp

import kotlin.math.*

/** Same fitted ridge coefficients and 27 historical features as the uploaded v13 APK.
 * Evaluation aligns calendar dates, excludes the latest (possibly open) daily bar,
 * and reports excess return, not actual portfolio profit. Current-universe and fitted-model bias remain.
 */
internal object Backtest {
 internal val w10=doubleArrayOf(.01317,.00183,-.00286,-.00938,.00054,-.00136,.02278,.00979,.00383,.00482,.0088,.01816,.00299,-.01337,-.00273,.00942,.00588,-.015,.01399,.00502,.00223,.00226,-.00002,.00121,.0058,-.00586,.02038)
 internal val w20=doubleArrayOf(.01582,.00205,-.00287,-.00601,.00115,.00021,.02721,.00434,.00244,.00225,.00447,.02216,.00333,-.01094,-.00298,.01114,.0096,-.00886,.01407,.00304,.00103,.00067,.00067,.0025,.00172,-.002,.0168)
 internal fun features(b:List<Bar>,i:Int):DoubleArray {
  val C=b.map{it.c};val H=b.map{it.h};val W=b.map{it.l};val V=b.map{it.v};val O=b.map{it.o}
  fun sl(a:List<Double>,n:Int)=a.subList(i-n+1,i+1)
  fun dr(k:Int)=C[k]/C[k-1]-1
  fun rets(n:Int)=(i-n+1..i).map{dr(it)}
  fun r(n:Int)=C[i]/C[i-n]-1
  fun spread(a:List<Double>)=sd(a).coerceAtLeast(1e-9)
  fun atr(k:Int)=(k-13..k).map{max(H[it]-W[it],max(abs(H[it]-C[it-1]),abs(W[it]-C[it-1])))}.average()
  fun bw(k:Int):Double {val a=C.subList(k-19,k+1);return 4*spread(a)/a.average()}
  val c=C[i];val r20=rets(20);val r60=rets(60);val r120=rets(120);val av20=V.subList(i-20,i).average().coerceAtLeast(1.0);val av120=sl(V,120).average().coerceAtLeast(1.0);val s50=sl(C,50).average();val s200=sl(C,200).average()
  val a=atr(i);val dif=(i-13..i).map{C[it]-C[it-1]};val g=dif.sumOf{max(it,0.0)};val l=dif.sumOf{max(-it,0.0)};val rsi=if(l==0.0)100.0 else 100-100/(1+g/l)
  val ws=(i-119..i).map{bw(it)};val frac=ws.count{it<ws.last()}/120.0
  val lc=sl(C,60).map{ln(it)};val ym=lc.average();val sxy=lc.mapIndexed{k,y->(k-29.5)*(y-ym)}.sum();val sxx=(0..59).sumOf{(it-29.5).pow(2)};val syy=lc.sumOf{(it-ym).pow(2)}
  val tq=if(syy>0)sxy/sxx*(sxy*sxy/(sxx*syy))*100 else Double.NaN
  val ak=(i-9..i).sumOf{((C[it]-W[it])-(H[it]-C[it]))/(H[it]-W[it]).coerceAtLeast(1e-9)*V[it]};val vs=sl(V,10).sum()
  val ob=(i-19..i).sumOf{sign(dr(it))*V[it]};val ov=sl(V,20).sum()
  fun don(n:Int):Double=if(c>H.subList(i-n,i).maxOrNull()!!)1.0 else if(c<W.subList(i-n,i).minOrNull()!!)-1.0 else 0.0
  val h30=H.subList(i-30,i).maxOrNull()!!;val l30=W.subList(i-30,i).minOrNull()!!;val ok=(h30-l30)/atr(i-1)<4.5&&c>h30&&c>s50
  val hh=sl(H,30).maxOrNull()!!;val kk=(hh-sl(W,30).minOrNull()!!)/a
  return doubleArrayOf(C[i-21]/C[i-252]-1,C[i-21]/C[i-126]-1,C[i-21]/C[i-63]-1,-r(21),-r(5),-r(1),c/sl(C,252).maxOrNull()!!,-spread(r60),r120.count{it>0}/120.0-.5,tq,(c-s50)/spread(sl(C,50)),c/s200-1,rsi-50,V[i]/av20,av20/av120,ak/vs,ob/ov,a/c,1-frac,(c-sl(W,20).minOrNull()!!)/(sl(H,20).maxOrNull()!!-sl(W,20).minOrNull()!!).coerceAtLeast(1e-9),don(20),don(55),if(ok)1.0 else 0.0,if(!ok&&kk<4.5&&c>=.975*hh&&c<=hh&&c>s50)1.0 else 0.0,O[i]/C[i-1]-1,(H[i]-W[i])/a,-r20.maxOrNull()!!)
 }
 fun evaluate(input:List<List<Bar>>,months:Int):String {
  val all=input.map{Legacy.completed(it)}.filter{it.size>=300}
  if(all.size<20)return "Yeterli tarihsel veri yok (en az 20 hisse gerekli)."
  val index=all.map{b->b.mapIndexed{i,x->(x.time+10800)/86400 to i}.toMap()}
  val dates=index.flatMap{it.keys}.groupingBy{it}.eachCount().filterValues{it>=20}.keys.sorted().takeLast(months*31)
  val sums=Array(2){Array(4){mutableListOf<Double>()}};val hits=Array(2){Array(4){mutableListOf<Double>()}}
  val groups=listOf(0.0 to .1,0.0 to .2,.8 to 1.0,.9 to 1.0)
  var used=0
  for(day in dates.filterIndexed{i,_->i%7==0}){
   val f=all.indices.mapNotNull{j->val i=index[j][day] ?: return@mapNotNull null;if(i<256||i+20>=all[j].size)null else Triple(j,i,features(all[j],i))}
   if(f.size<20)continue
   used++
   val scores=DoubleArray(f.size)
   for(k in w10.indices){
    val v=f.map{it.third[k]};val valid=v.filter{it.isFinite()}.sorted()
    if(valid.isEmpty())continue
    for(j in v.indices){val x=v[j];if(x.isFinite()){val q=(valid.count{it<x}+valid.count{it<=x})/2.0/valid.size-.5;scores[j]+=(w10[k]+w20[k])/2*q}}
   }
   val sorted=f.indices.sortedByDescending{scores[it]}
   for((hidx,h) in listOf(10,20).withIndex()){
    val returns=f.map{(j,i,_)->all[j][i+h].c/all[j][i].c-1};val med=returns.sorted()[returns.size/2]
    for((k,g) in groups.withIndex()){
     val selected=sorted.subList((g.first*f.size).toInt(),max((g.first*f.size).toInt()+1,(g.second*f.size).toInt())).map{returns[it]-med}
     sums[hidx][k].add(selected.average());hits[hidx][k].add(selected.count{if(k<2)it>0 else it<0}.toDouble()/selected.size)
    }
   }
  }
  return buildString{
   append("Ridge v1 • "+all.size+" hisse • "+used+" tarih\n")
   for((i,n) in listOf("En iyi %10 (AL)","En iyi %20","En kötü %20","En kötü %10 (SAT)").withIndex()){
    append("\n"+n+"\n");for(h in 0..1)append((10+10*h).toString()+"g fark: "+pct(sums[h][i].average())+" · isabet "+pct(hits[h][i].average())+"\n")
   }
   append("\nOrtanca hisseye göre fark; komisyon/gerçek portföy getirisi değildir. Model bu verilerle seçilmiş olabilir; bugünkü hisse evreni geçmişi temsil etmeyebilir.")
  }
 }
}
