package com.fongmi.android.tv.server.process;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OcrDetectionTest {

    @Test
    public void chineseTextIsNotJapanese() {
        assertFalse(Ocr.isJapanese("夸克网盘\n工具软件\n按修改时间\nTV播放器\nAI工具"));
    }

    @Test
    public void singleMisreadKanaIsNotJapanese() {
        // 日文模型把中文 "工" 误认成片假名 "エ"，这类零星假名不能判定为日文
        assertFalse(Ocr.isJapanese("春克図森/工具牧件\n按修改討何↓\nエ具軟件\nTV播放器\n2026-11-20 21:12"));
    }

    @Test
    public void sparseKanaInLongChineseTextIsNotJapanese() {
        assertFalse(Ocr.isJapanese("エ具軟件\nAdobe資源汇总\nJetBrains三种激活方式\nAI工具\n文件\n传输\n会員"));
    }

    @Test
    public void japaneseTextIsJapanese() {
        assertTrue(Ocr.isJapanese("こんにちは、世界"));
    }

    @Test
    public void mixedJapaneseWithKanjiIsJapanese() {
        assertTrue(Ocr.isJapanese("今日はいい天気ですね。明日は雨が降ります。"));
    }

    @Test
    public void shortJapaneseIsJapanese() {
        assertTrue(Ocr.isJapanese("ありがとう"));
    }

    @Test
    public void englishTextIsNotJapanese() {
        assertFalse(Ocr.isJapanese("Hello World 2026\nFongMi TV OCR"));
    }

    @Test
    public void emptyTextIsNotJapanese() {
        assertFalse(Ocr.isJapanese(""));
        assertFalse(Ocr.isJapanese("123 456 \n\t"));
    }

    @Test
    public void katakanaOnlyIsJapanese() {
        assertTrue(Ocr.isJapanese("テレビ"));
    }
}
