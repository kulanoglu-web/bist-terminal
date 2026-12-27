package com.bistterminal.nativeapp
import org.junit.Test
import org.junit.Assert.*
class StockSearchTest {
 private val options=listOf(StockOption("THYAO","Türk Hava Yolları"),StockOption("TAVHL","TAV Havalimanları"),StockOption("BIMAS","BİM Birleşik Mağazalar"),StockOption("ISCTR","Türkiye İş Bankası"),StockOption("TURSG","Türkiye Sigorta"))
 @Test fun tickerPrefix(){assertEquals("THYAO",StockSearch.rank(options,"thy").first().symbol)}
 @Test fun turkishCompany(){assertEquals("BIMAS",StockSearch.rank(options,"bim birlesik").first().symbol);assertEquals("THYAO",StockSearch.rank(options,"turk hava").first().symbol)}
 @Test fun exactAndAmbiguity(){assertEquals("THYAO",StockSearch.resolve(options,"thyao")?.symbol);assertNull(StockSearch.resolve(options,"turkiye"));assertTrue(StockSearch.rank(options,"unbekannt").isEmpty())}
}
