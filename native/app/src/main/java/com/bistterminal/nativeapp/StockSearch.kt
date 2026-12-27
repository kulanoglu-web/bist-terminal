package com.bistterminal.nativeapp

import java.text.Normalizer
import java.util.Locale

internal data class StockOption(val symbol:String,val name:String,val sector:String="",val price:Double=Double.NaN) {
 override fun toString()=symbol
}

internal object StockSearch {
 fun normalize(s:String):String=Normalizer.normalize(s.trim().replace('ı','i'),Normalizer.Form.NFD)
  .replace(Regex("\\p{M}+"),"").uppercase(Locale.ROOT)
 fun rank(options:List<StockOption>,query:String,limit:Int=10):List<StockOption>{
  val q=normalize(query);if(q.isEmpty())return emptyList()
  val words=q.split(Regex("\\s+")).filter{it.isNotBlank()}
  return options.mapNotNull{o->
   val code=normalize(o.symbol);val name=normalize(o.name);val sec=normalize(o.sector)
   val score=when{
    code==q->0
    code.startsWith(q)->1
    name==q->2
    name.startsWith(q)->3
    name.split(Regex("[^A-Z0-9]+")).any{it.startsWith(q)}->4
    code.contains(q)->5
    words.all{(code+" "+name).contains(it)}->6
    sec.contains(q)->7
    else->null
   }
   score?.let{it to o}
  }.sortedWith(compareBy<Pair<Int,StockOption>>{it.first}.thenBy{it.second.symbol}).take(limit).map{it.second}
 }
 fun resolve(options:List<StockOption>,query:String):StockOption?{
  val q=normalize(query);if(q.isBlank())return null
  return options.firstOrNull{normalize(it.symbol)==q}?:options.firstOrNull{normalize(it.name)==q}?:rank(options,query,2).singleOrNull()
 }
}
