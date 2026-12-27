package com.bistterminal.nativeapp
import org.json.JSONObject
import org.json.JSONArray
import kotlin.math.*

internal object ModelExplain {
 val keys=listOf("mom12_1","mom6_1","mom3_1","rev21","rev5","rev1","nearHigh","lowvol","smooth","tq","dist50","dist200","rsi","volz","volchg","akp","obv","atrp","sqz","rng20","don20","don55","bbS","bbN","gap","rngX","maxr")
 private val names=listOf("12-1 ay momentum","6-1 ay momentum","3-1 ay momentum","21 gün getiri (ters)","5 gün getiri (ters)","1 gün getiri (ters)","52H zirveye yakınlık","Düşük oynaklık","Yükselen gün oranı","Trend kalitesi","SMA50 uzaklığı","SMA200 uzaklığı","RSI","Hacim oranı","Hacim eğilimi","Birikim","OBV","ATR %","Bollinger sıkışması","20g aralık konumu","20g kırılım yönü","55g kırılım yönü","Taze baz kırılımı","Baz kırılımı adayı","Açılış boşluğu","Günlük aralık","20g en büyük yükseliş (ters)")
 fun percentile(a:JSONArray?,v:Double):Double{
  if(a==null||a.length()==0||!v.isFinite())return .5
  var lo=0;var hi=0
  for(i in 0 until a.length()){val x=a.optDouble(i,Double.NaN);if(x<v)lo++;if(x<=v)hi++}
  return (lo+hi)/2.0/a.length()
 }
 fun contributions(d:List<Bar>,scan:JSONObject):List<Pair<String,Double>>{
  val x=Legacy.completed(d);if(x.size<260)return emptyList();val f=Backtest.features(x,x.lastIndex);val fq=scan.optJSONObject("fq")
  return keys.indices.map{i->names[i] to (Backtest.w10[i]+Backtest.w20[i])/2*(percentile(fq?.optJSONArray(keys[i]),f[i])-.5)}.sortedByDescending{it.second}
 }
}
