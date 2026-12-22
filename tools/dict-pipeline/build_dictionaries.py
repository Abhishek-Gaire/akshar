#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Reproducible, license-audited dictionary pipeline for Akshar (अक्षर).

Generates verified Nepali (ne_NP, LGPL-2.1 data pack) and English (en_US,
SCOWL Permissive) dictionary assets plus provenance manifests using only
Python 3 standard library modules (zero pip dependencies).
"""

from __future__ import annotations

import argparse
import datetime
import hashlib
import json
import os
import re
import shutil
import sys
import unicodedata
import urllib.request
from pathlib import Path
from typing import Dict, Iterable, List, Optional, Sequence, Set, Tuple

_PIPELINE_DIR = Path(__file__).resolve().parent
if str(_PIPELINE_DIR) not in sys.path:
    sys.path.insert(0, str(_PIPELINE_DIR))

import akd_compiler  # noqa: E402

# Flag bitmask constants shared across Akshar TSV dictionaries
FLAG_NONE = 0
FLAG_OFFENSIVE = 1 << 0  # Bit 0 (value 1): suppress from unsolicited suggestions; never censors explicit typing
FLAG_VARIANT = 1 << 1    # Bit 1 (value 2): living orthographic variant retained alongside primary standard form

# Legacy fake-vowel sequences occasionally found in older Nepali sources
FAKE_VOWEL_REPLACEMENTS: Tuple[Tuple[str, str], ...] = (
    ("अा", "आ"),
    ("अो", "ओ"),
    ("अौ", "औ"),
    ("अे", "ए"),
    ("अै", "ऐ"),
    ("एे", "ऐ"),
)

# Devanagari Unicode character classes for strict orthographic validation
DEVANAGARI_CONSONANTS: Set[int] = set(range(0x0915, 0x093A)) | set(range(0x0958, 0x0960))
DEVANAGARI_LETTERS: Set[int] = set(range(0x0904, 0x093A)) | set(range(0x0958, 0x0962))
DEVANAGARI_MATRAS: Set[int] = (
    set(range(0x093E, 0x094D))
    | {0x094E, 0x094F, 0x0955, 0x0956, 0x0957, 0x0962, 0x0963}
)
DEVANAGARI_SIGNS: Set[int] = {0x0900, 0x0901, 0x0902, 0x0903}
DEVANAGARI_HALANTA: int = 0x094D
DEVANAGARI_NUKTA: int = 0x093C
DEVANAGARI_DISALLOWED: Set[int] = set(range(0x0964, 0x0971))  # danda, digits, abbreviation sign

ENGLISH_WORD_RE = re.compile(r"^[A-Za-z][A-Za-z'-]*$")
ROMANIZED_ALIAS_RE = re.compile(r"^[A-Za-z0-9' -]+$")
SINGLE_CHAR_ENGLISH_WORDS = {"a", "A", "I"}

# Tier-1 closed-class Nepali Hunspell flags (pronouns, demonstratives, irregular verbs, adjectives)
NEPALI_CLOSED_CLASS_FLAGS: Set[str] = {
    "2", "3", "4", "5", "6", "7", "10", "11", "12", "13", "14", "16", "19",
}

# Priority Nepali suffixes authorized by ne_NP.aff for everyday roots
NEPALI_PRIORITY_SUFFIXES: Set[str] = {
    "को", "का", "की", "मा", "ले", "लाई", "बाट", "सँग", "सँगै",
    "हरू", "हरूको", "हरूका", "हरूमा", "हरूले", "हरूलाई", "हरूबाट", "हरूसँग",
    "न", "नु", "छु", "छ", "छन्", "छौ", "छौँ", "न्छु", "न्छ", "न्छन्", "न्छौ", "न्छौँ",
    "ँछु", "ँछ", "ँछन्", "ने", "एको", "एका", "एकी", "एर",
    "ेको", "ेका", "ेकी", "ेर", "यो", "ए", "दै", "ँदै",
    "थ्यो", "थे", "दैन", "ँदैन", "ैन", "ोस्", "ओस्", "ा", "ी", "ो",
}

NEPALI_FLAG1_CORE_SUFFIXES: Set[str] = {
    "न", "नु", "ने", "ेको", "ेका", "ेकी", "ेर", "छु", "छ", "छन्", "दै", "यो", "ए",
}
NEPALI_VERB89_BASE_SUFFIXES: Set[str] = {"नु", "ने"}
NEPALI_VERB89_EXTRA_SUFFIXES: Set[str] = {"एको", "ेको", "एर", "ेर", "न्छ", "ँछ"}
NEPALI_NOUN_TIER4_SUFFIXES: Tuple[str, ...] = ("हरू", "को", "मा", "ले", "लाई", "का", "बाट", "सँग")

# Provisional frequency ranking: everyday high-frequency Nepali function, conversational,
# and Akshar validation vocabulary (ranks natural Nepali at the top pending corpus calibration).
NEPALI_TOP_FREQ_TIER1: Tuple[str, ...] = (
    "छ", "र", "मा", "को", "ले", "लाई", "पनि", "हो", "म", "तपाईं", "तपाईँ",
    "हामी", "तिमी", "ऊ", "उहाँ", "यो", "त्यो", "के", "किन", "कहाँ", "कहिले", "कसरी",
    "नेपाल", "नेपाली", "नमस्ते", "नमस्कार", "धन्यवाद", "काठमाडौं", "काठमाडौँ",
    "हुन्छ", "छैन", "होइन", "गर्न", "गर्नु", "गर्छ", "गर्छु", "गर्छन्", "गर्ने",
    "गरेको", "गरेर", "गर्नुहोस्", "भएको", "भयो", "भने", "थियो", "थिए", "छन्", "छु",
    "जान्छ", "जानु", "आउँछ", "आउनु", "राम्रो", "धेरै", "सबै", "आज", "भोलि", "हिजो",
    "अहिले", "मेरो", "हाम्रो", "तिम्रो", "तपाईंको", "तपाईँको", "उसको", "यसको", "त्यसको",
    "तर", "अनि", "वा", "तथा", "लागि", "बाट", "सँग", "माथि", "तल", "भित्र", "बाहिर",
    "मात्र", "अरु", "अर्को", "केही", "कोही", "पर्छ", "सक्छ", "लाग्छ", "चाहिन्छ", "थाहा",
    "मान्छे", "घर", "काम", "देश", "समय", "कुरा", "साथी", "परिवार", "पानी", "खाना",
    "किताब", "भाषा", "अक्षर", "संस्कृति", "दृष्टिकोण", "स्वतन्त्रता", "साहित्य",
    "विद्यार्थी", "स्वास्थ्य", "अन्तर्राष्ट्रिय", "राष्ट्र", "राष्ट्रियता", "जिम्मेवारी",
    "प्रतिनिधित्व", "श्रद्धाञ्जली", "प्रज्ञा", "कर्तव्य", "उत्कृष्ट", "शृङ्खला", "सङ्ग्रह", "सङ्घर्ष",
)

NEPALI_TOP_FREQ_TIER2: Tuple[str, ...] = (
    "मलाई", "तिमीलाई", "हामीलाई", "तपाईंलाई", "तपाईँलाई", "उसलाई", "यसलाई", "त्यसलाई",
    "मैले", "तिमीले", "हामीले", "तपाईंले", "तपाईँले", "उसले", "यसले", "त्यसले",
    "मेरा", "मेरी", "हाम्रा", "हाम्री", "तिम्रा", "तिम्री", "तपाईंहरू", "हामीहरू",
    "यहाँ", "त्यहाँ", "जहाँ", "अगाडि", "पछाडि", "नजिक", "टाढा", "बीचमा", "बिचमा",
    "सधैँ", "सधैं", "पटक", "मात्रै", "जस्तै", "बारेमा", "अनुसार", "साथ", "बिना", "विना",
    "बिहान", "दिउँसो", "बेलुका", "राति", "दिन", "रात", "हप्ता", "महिना", "वर्ष", "पर्सि", "अस्ति",
    "नराम्रो", "ठूलो", "सानो", "नयाँ", "पुरानो", "मीठो", "तातो", "चिसो", "सजिलो", "गाह्रो",
    "खुसी", "दुःख", "माया", "प्रेम", "शान्ति", "सुरक्षा", "सफलता", "शुभकामना", "बधाई", "स्वागत",
    "कृपया", "माफ", "सञ्चै", "सन्चै", "ठीक", "ठिक", "कस्तो", "कस्ता", "कस्ती", "यस्तो", "त्यस्तो",
    "भन्नु", "भन्छ", "भन्छु", "भनेको", "भनेर", "भन्यो", "भन्नुहोस्",
    "हेर्नु", "हेर्छ", "हेर्छु", "हेरेको", "हेरेर", "हेर्नुहोस्",
    "बस्नु", "बस्छ", "बस्छु", "बसेको", "बसेर", "बस्नुहोस्",
    "खानु", "खान्छ", "खान्छु", "खान्छन्", "खाएको", "खाएर", "खायो", "खानुहोस्",
    "पिउनु", "पिउँछ", "पिउँछु", "पिएको", "पिएर", "पियो",
    "दिनु", "दिन्छ", "दिन्छु", "दिएको", "दिएर", "दिनुहोस्",
    "लिनु", "लिन्छ", "लिन्छु", "लिएको", "लिएर", "लिनुहोस्",
    "आउनुहोस्", "जानुहोस्", "राख्नुहोस्", "पठाउनुहोस्",
    "लेख्नु", "लेख्ने", "लेखेको", "पढ्नु", "पढ्ने", "पढेको",
    "बोल्नु", "बोल्ने", "बोलेको", "सुन्नु", "सुन्ने", "सुनेको",
    "खेल्नु", "खेल्ने", "चल्नु", "चल्ने", "बनाउनु", "बनाउने", "पठाउनु", "पठाउने",
    "सोध्नु", "बताउनु", "बुझ्नु", "सिक्नु", "चिन्नु", "पुग्नु", "उठ्नु", "सुत्नु",
    "हिँड्नु", "खोज्नु", "भेट्नु", "किन्नु", "बेच्नु", "मिल्नु", "छोड्नु", "सोच्नु",
    "हुनु", "हुने", "हुन्छु", "हुन्छन्", "हुँदैन", "गर्दै", "जाँदै", "आउँदै", "छैनन्", "होइनन्",
    "थिएन", "थिएनन्", "पर्दैन", "सक्दैन", "मिल्दैन", "लाग्दैन", "चाहिएन", "पुग्दैन",
    "नेपालको", "नेपालमा", "नेपालीहरू", "पोखरा", "ललितपुर", "भक्तपुर", "विराटनगर", "वीरगन्ज",
    "धरान", "बुटवल", "नेपालगन्ज", "धनगढी", "जनकपुर", "हेटौंडा", "भरतपुर", "इटहरी", "मुस्ताङ",
    "आमा", "बुबा", "दाइ", "दिदी", "भाइ", "बहिनी", "छोरा", "छोरी", "बच्चा", "मानिस", "जनता",
    "शिक्षक", "विद्यालय", "कलेज", "विश्वविद्यालय", "सरकार", "समाचार", "प्रहरी", "अस्पताल",
    "बजार", "पैसा", "चिया", "दाल", "भात", "तरकारी", "फलफूल", "मोबाइल", "कम्प्युटर", "इन्टरनेट",
    "शब्द", "सन्देश", "फोटो", "गीत", "खेल", "सहर", "गाउँ", "बाटो", "हिमाल", "पहाड", "तराई",
    "नदी", "वन", "फूल", "रुख", "मौसम", "जिल्ला", "प्रदेश", "अधिकार", "विकास", "शिक्षा",
    "व्यापार", "कृषि", "पर्यटन", "उद्योग", "अर्थतन्त्र", "संविधान", "कानुन", "अदालत", "निर्वाचन",
    "अनुभव", "विचार", "सपना", "समस्या", "समाधान", "निर्णय", "योजना", "कार्यक्रम", "बैठक",
    "अवसर", "प्रयास", "परिणाम", "जानकारी", "सुविधा", "सेवा", "संस्था", "कम्पनी", "कार्यालय",
    "विभाग", "मन्त्रालय", "अध्यक्ष", "मन्त्री", "प्रधानमन्त्री", "राष्ट्रपति", "नागरिक", "समाज",
    "एक", "दुई", "तीन", "चार", "पाँच", "छ", "सात", "आठ", "नौ", "दस", "सय", "हजार", "लाख", "करोड",
)

# Core everyday Nepali roots that receive full authorized priority suffix expansion from ne_NP.aff
NEPALI_CORE_EXPANSION_ROOTS: Set[str] = {
    # Everyday verbs (as stems in ne_NP.dic)
    "गर्", "हु", "जा", "आउ", "खा", "भन्", "बस्", "हेर्", "बोल्", "सुन्", "लेख्", "पढ्",
    "खेल्", "चल्", "सक्", "पाउ", "दि", "लि", "राख्", "निकाल्", "बनाउ", "पठाउ", "सोध्",
    "बताउ", "बुझ्", "सिक्", "चिन", "लाग्", "पुग्", "उठ्", "सुत्", "हिँड्", "दौड्", "कुर्",
    "खोज्", "भेट्", "किन्", "बेच्", "मिल्", "छोड्", "थाल्", "पर्", "गराउ", "देखाउ", "ल्याउ",
    "लैजा", "पकाउ", "चलाउ", "मान्", "रोक्", "खोल्", "सोच्", "चाह", "हास्", "रु", "धु", "भ",
    # Everyday nouns, pronouns, and places
    "नेपाल", "नेपाली", "काठमाडौं", "काठमाडौँ", "पोखरा", "ललितपुर", "भक्तपुर", "मान्छे", "मानिस",
    "घर", "देश", "समय", "काम", "कुरा", "जीवन", "संसार", "परिवार", "साथी", "आमा", "बुबा",
    "दाइ", "दिदी", "भाइ", "बहिनी", "छोरा", "छोरी", "बच्चा", "विद्यार्थी", "शिक्षक", "विद्यालय",
    "किताब", "पुस्तक", "भाषा", "संस्कृति", "साहित्य", "इतिहास", "सरकार", "समाचार", "प्रहरी",
    "अस्पताल", "स्वास्थ्य", "पानी", "खाना", "चिया", "बजार", "पैसा", "मोबाइल", "कम्प्युटर",
    "इन्टरनेट", "अक्षर", "शब्द", "सन्देश", "फोटो", "गीत", "खेल", "दिन", "रात", "बिहान",
    "बेलुका", "हप्ता", "महिना", "वर्ष", "सहर", "गाउँ", "बाटो", "हिमाल", "पहाड", "तराई",
    "नदी", "वन", "फूल", "रुख", "मौसम", "जिल्ला", "प्रदेश", "अधिकार", "स्वतन्त्रता", "विकास",
    "शिक्षा", "व्यापार", "कृषि", "पर्यटन", "उद्योग", "अर्थतन्त्र", "संविधान", "कानुन", "अदालत",
    "निर्वाचन", "दृष्टिकोण", "अनुभव", "विचार", "सपना", "खुसी", "दुःख", "माया", "प्रेम",
    "शान्ति", "सुरक्षा", "समस्या", "समाधान", "निर्णय", "योजना", "कार्यक्रम", "बैठक", "अवसर",
    "प्रयास", "सफलता", "परिणाम", "जानकारी", "सुविधा", "सेवा", "संस्था", "कम्पनी", "कार्यालय",
    "विभाग", "मन्त्रालय", "अध्यक्ष", "मन्त्री", "प्रधानमन्त्री", "राष्ट्रपति", "नागरिक", "जनता",
    "समाज", "समुदाय", "तपाईँ", "उहाँ", "आफू", "तिमी", "हामी", "सबै", "अर्को", "राष्ट्र", "जिम्मेवारी",
}

# Small, audited Akshar living-Nepali additions (CC0-1.0 / Apache-2.0 contributions merged into
# the LGPL-2.1 data pack) covering Nepal Academy standard anusvara forms and everyday honorifics
# absent from the 2006 MPP .dic/.aff snapshot. Tuple: (word, flags)
NEPALI_LIVING_ESSENTIALS: Tuple[Tuple[str, int], ...] = (
    ("र", FLAG_NONE),
    ("लाई", FLAG_NONE),
    ("ऊ", FLAG_NONE),
    ("मलाई", FLAG_NONE),
    ("अरु", FLAG_NONE),
    ("कोही", FLAG_NONE),
    ("चाहिन्छ", FLAG_NONE),
    ("चाहिएन", FLAG_NONE),
    ("बीचमा", FLAG_NONE),
    ("सधैँ", FLAG_NONE),
    ("बारेमा", FLAG_NONE),
    ("नराम्रो", FLAG_NONE),
    ("सञ्चै", FLAG_NONE),
    ("कस्ती", FLAG_NONE),
    ("दस", FLAG_NONE),
    ("तपाईं", FLAG_NONE),
    ("तपाईंको", FLAG_NONE),
    ("तपाईंका", FLAG_NONE),
    ("तपाईंकी", FLAG_NONE),
    ("तपाईंलाई", FLAG_NONE),
    ("तपाईंले", FLAG_NONE),
    ("तपाईंमा", FLAG_NONE),
    ("तपाईंबाट", FLAG_NONE),
    ("तपाईंसँग", FLAG_NONE),
    ("तपाईंहरू", FLAG_NONE),
    ("तपाईंहरूको", FLAG_NONE),
    ("तपाईंहरूलाई", FLAG_NONE),
    ("गर्नुहोस्", FLAG_NONE),
    ("आउनुहोस्", FLAG_NONE),
    ("जानुहोस्", FLAG_NONE),
    ("दिनुहोस्", FLAG_NONE),
    ("लिनुहोस्", FLAG_NONE),
    ("बस्नुहोस्", FLAG_NONE),
    ("हेर्नुहोस्", FLAG_NONE),
    ("खानुहोस्", FLAG_NONE),
    ("भन्नुहोस्", FLAG_NONE),
    ("राख्नुहोस्", FLAG_NONE),
    ("पठाउनुहोस्", FLAG_NONE),
    ("लेख्नुहोस्", FLAG_NONE),
    ("पढ्नुहोस्", FLAG_NONE),
    ("सुन्नुहोस्", FLAG_NONE),
    ("बोल्नुहोस्", FLAG_NONE),
    ("खान्छ", FLAG_NONE),
    ("खान्छु", FLAG_NONE),
    ("खान्छन्", FLAG_NONE),
    ("खान्छौ", FLAG_NONE),
    ("खान्छौँ", FLAG_NONE),
    ("खाएको", FLAG_NONE),
    ("खाएका", FLAG_NONE),
    ("खाएकी", FLAG_NONE),
    ("खाएर", FLAG_NONE),
    ("खायो", FLAG_NONE),
    ("खाए", FLAG_NONE),
    ("पिउनु", FLAG_NONE),
    ("पिउने", FLAG_NONE),
    ("पिउँछ", FLAG_NONE),
    ("पिउँछु", FLAG_NONE),
    ("पिउँछन्", FLAG_NONE),
    ("पिएको", FLAG_NONE),
    ("पिएर", FLAG_NONE),
    ("पियो", FLAG_NONE),
    # Widely typed living orthographic variants (secondary weight, FLAG_VARIANT)
    ("तपाई", FLAG_VARIANT),
    ("संग्रह", FLAG_VARIANT),
    ("बिचार", FLAG_VARIANT),
    ("सधैं", FLAG_VARIANT),
    ("सन्चै", FLAG_VARIANT),
    ("ठिक", FLAG_VARIANT),
    ("चाहिं", FLAG_VARIANT),
    ("बिचमा", FLAG_VARIANT),
)

# Provisional frequency weighting for everyday English words (ONLY boosts words present in SCOWL!)
ENGLISH_TOP_TIER1: Tuple[str, ...] = (
    "the", "of", "to", "and", "a", "in", "is", "it", "you", "that", "he", "was", "for", "on",
    "are", "with", "as", "i", "his", "they", "be", "at", "one", "have", "this", "from", "or",
    "had", "by", "not", "but", "what", "all", "were", "we", "when", "your", "can", "said",
    "there", "use", "an", "each", "which", "she", "do", "how", "their", "if", "will", "up",
    "other", "about", "out", "many", "then", "them", "these", "so", "some", "her", "would",
    "make", "like", "him", "into", "time", "has", "look", "two", "more", "write", "go", "see",
    "number", "no", "way", "could", "people", "my", "than", "first", "water", "been", "call",
    "who", "am", "its", "now", "find", "long", "down", "day", "did", "get", "come", "made",
    "may", "part", "over", "new", "sound", "take", "only", "little", "work", "know", "place",
    "year", "live", "me", "back", "give", "most", "very", "after", "thing", "our", "just",
    "name", "good", "sentence", "man", "think", "say", "great", "where", "help", "through",
    "much", "before", "line", "right", "too", "mean", "old", "any", "same", "tell", "boy",
    "follow", "came", "want", "show", "also", "around", "form", "three", "small", "set", "put",
    "end", "does", "another", "well", "large", "must", "big", "even", "such", "because", "turn",
    "here", "why", "ask", "went", "men", "read", "need", "land", "different", "home", "us",
    "move", "try", "kind", "hand", "picture", "again", "change", "off", "play", "spell", "air",
    "away", "animal", "house", "point", "page", "letter", "mother", "answer", "found", "study",
    "still", "learn", "should", "world", "high", "every", "near", "add", "food", "between",
    "own", "below", "country", "plant", "last", "school", "father", "keep", "tree", "never",
    "start", "city", "earth", "eye", "light", "thought", "head", "under", "story", "saw",
    "left", "don't", "few", "while", "along", "might", "close", "something", "seem", "next",
    "hard", "open", "example", "begin", "life", "always", "those", "both", "paper", "together",
    "got", "group", "often", "run", "important", "until", "children", "side", "feet", "car",
    "mile", "night", "walk", "white", "sea", "began", "grow", "took", "river", "four", "carry",
    "state", "once", "book", "hear", "stop", "without", "second", "later", "miss", "idea",
    "enough", "eat", "face", "watch", "far", "really", "almost", "let", "above", "girl",
    "sometimes", "mountain", "cut", "young", "talk", "soon", "list", "song", "being", "leave",
    "family", "it's", "i'm", "that's", "can't", "won't", "you're", "we're", "they're", "he's",
    "she's", "isn't", "aren't", "wasn't", "weren't", "didn't", "doesn't", "haven't", "hasn't",
    "wouldn't", "couldn't", "shouldn't", "what's", "there's", "here's", "who's", "let's",
    "i've", "i'll", "i'd", "you've", "you'll", "we've", "we'll", "they've", "they'll",
)

ENGLISH_TOP_TIER2: Tuple[str, ...] = (
    "hello", "hi", "hey", "bye", "goodbye", "please", "thank", "thanks", "sorry", "yes", "ok",
    "okay", "sure", "welcome", "morning", "afternoon", "evening", "today", "tomorrow",
    "yesterday", "week", "month", "years", "days", "hours", "minutes", "seconds", "monday",
    "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "january", "february",
    "march", "april", "june", "july", "august", "september", "october", "november", "december",
    "nepal", "nepali", "kathmandu", "pokhara", "himalaya", "himalayas", "everest", "english",
    "keyboard", "phone", "mobile", "message", "messages", "text", "chat", "email", "mail",
    "photo", "photos", "video", "videos", "music", "app", "apps", "internet", "online",
    "offline", "website", "search", "download", "upload", "update", "settings", "language",
    "languages", "word", "words", "typing", "type", "send", "sent", "sending", "call", "called",
    "calling", "meeting", "office", "friend", "friends", "love", "happy", "best", "better",
    "bad", "worse", "worst", "nice", "great", "awesome", "cool", "fine", "ready", "busy",
    "free", "done", "going", "coming", "making", "taking", "getting", "working", "worked",
    "works", "looking", "looked", "saying", "trying", "tried", "using", "used", "playing",
    "played", "running", "writing", "written", "reading", "seeing", "seen", "giving", "given",
    "knowing", "known", "thinking", "feeling", "felt", "wanted", "needed", "started", "asked",
    "helped", "called", "happened", "things", "people", "person", "woman", "women", "child",
    "mother", "father", "brother", "sister", "parents", "teacher", "student", "students",
    "doctor", "hospital", "police", "government", "news", "market", "money", "price", "shop",
    "buy", "bought", "sell", "sold", "pay", "paid", "coffee", "tea", "lunch", "dinner",
    "breakfast", "room", "bed", "table", "chair", "door", "window", "road", "street", "bus",
    "bike", "train", "flight", "airport", "hotel", "ticket", "weather", "rain", "sun", "cold",
    "hot", "warm", "five", "six", "seven", "eight", "nine", "ten", "hundred", "thousand",
    "million", "billion", "zero", "half", "quarter", "north", "south", "east", "west", "king",
    "queen", "ink", "nest", "wing", "wings", "hers", "mine", "yours", "ours", "theirs",
    "myself", "yourself", "himself", "herself", "itself", "ourselves", "themselves",
    "everyone", "everybody", "everything", "someone", "somebody", "anyone", "anybody",
    "anything", "nothing", "nobody", "nowhere", "somewhere", "anywhere", "everywhere",
    "already", "still", "yet", "soon", "maybe", "perhaps", "probably", "definitely",
    "actually", "really", "truly", "honestly", "basically", "especially", "finally",
    "quickly", "slowly", "easily", "carefully", "simply", "clearly", "exactly", "completely",
    "problem", "problems", "question", "questions", "solution", "plan", "project", "team",
    "company", "business", "service", "system", "data", "file", "files", "code", "open",
    "source", "privacy", "security", "free", "public", "local", "national", "international",
    "health", "education", "science", "history", "culture", "literature", "freedom",
    "peace", "truth", "hope", "dream", "dreams", "future", "past", "present", "moment",
    "reason", "result", "results", "change", "changes", "support", "share", "shared",
    "check", "checked", "checking", "wait", "waiting", "waited", "keep", "kept", "hold",
    "held", "bring", "brought", "hear", "heard", "speak", "spoke", "spoken", "understand",
    "understood", "remember", "forget", "forgot", "forgotten", "believe", "agree", "decide",
    "decided", "choose", "chose", "chosen", "create", "created", "build", "built", "learn",
    "learned", "teach", "taught", "win", "won", "lose", "lost", "sleep", "slept", "wake",
    "woke", "drive", "drove", "walk", "walked", "walking", "stay", "stayed", "staying",
    "visit", "visited", "travel", "traveled", "enjoy", "enjoyed", "thankful", "grateful",
)

# Contraction / possessive roots allowed to take SCOWL flag M ('s)
ENGLISH_ALLOWED_M_ROOTS: Set[str] = {
    "it", "that", "what", "who", "where", "when", "why", "how", "there", "here", "he", "she",
    "let", "one", "everyone", "someone", "anyone", "nobody", "today", "tomorrow", "yesterday",
    "world", "people", "country", "nepal", "year", "day", "night", "life", "man", "woman",
    "child", "friend", "family", "mother", "father", "teacher", "student", "company", "team",
}

ENGLISH_PRIORITY_SFX_FLAGS: Tuple[str, ...] = ("S", "D", "G", "R", "T", "Y", "N", "V", "B", "L", "P", "Z", "J", "H", "X")
ENGLISH_PRIORITY_PFX_FLAGS: Tuple[str, ...] = ("I", "U", "A", "E", "C", "F", "K")


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def ensure_downloaded(url: str, dest: Path, expected_sha256: Optional[str], no_download: bool) -> str:
    dest.parent.mkdir(parents=True, exist_ok=True)
    if dest.exists():
        digest = sha256_file(dest)
        if expected_sha256 is None or digest == expected_sha256:
            return digest
        if no_download:
            raise RuntimeError(
                f"Cached file {dest} SHA-256 mismatch ({digest} != {expected_sha256}) and --no-download is set"
            )
    elif no_download:
        raise RuntimeError(f"Missing cached file {dest} and --no-download is set")

    print(f"[fetch] {url} -> {dest}")
    req = urllib.request.Request(url, headers={"User-Agent": "akshar-dict-pipeline/1.0"})
    tmp = dest.with_suffix(dest.suffix + ".tmp")
    with urllib.request.urlopen(req, timeout=60) as resp, tmp.open("wb") as out:
        shutil.copyfileobj(resp, out)
    tmp.replace(dest)

    digest = sha256_file(dest)
    if expected_sha256 and digest != expected_sha256:
        raise RuntimeError(
            f"SHA-256 mismatch for {url}: got {digest}, expected {expected_sha256}"
        )
    return digest


def normalize_nepali_word(word: str) -> str:
    w = word.replace("\ufeff", "").strip()
    w = unicodedata.normalize("NFC", w)
    for bad, good in FAKE_VOWEL_REPLACEMENTS:
        if bad in w:
            w = w.replace(bad, good)
    # Replace ASCII colon used as Devanagari visarga inside Nepali words
    if ":" in w:
        w = w.replace(":", "ः")
    # Strip stray leading/trailing ZWJ/ZWNJ while preserving valid medial ZWJ/ZWNJ (e.g. eyelash-ra र्‍)
    w = w.strip("\u200c\u200d")
    return w


def is_valid_devanagari_word(word: str) -> bool:
    if not word:
        return False
    has_letter = False
    prev: Optional[int] = None
    last_idx = len(word) - 1
    for i, ch in enumerate(word):
        cp = ord(ch)
        if cp in (0x200C, 0x200D):
            if i == 0 or i == last_idx:
                return False
            prev = cp
            continue
        if not (0x0900 <= cp <= 0x097F) or cp in DEVANAGARI_DISALLOWED:
            return False
        if cp in DEVANAGARI_LETTERS:
            has_letter = True
        if i == 0 and (
            cp in DEVANAGARI_MATRAS
            or cp in DEVANAGARI_SIGNS
            or cp in (DEVANAGARI_HALANTA, DEVANAGARI_NUKTA)
        ):
            return False
        if cp in DEVANAGARI_MATRAS:
            if prev not in DEVANAGARI_CONSONANTS and prev != DEVANAGARI_NUKTA:
                return False
        elif cp == DEVANAGARI_HALANTA:
            if prev not in DEVANAGARI_CONSONANTS and prev != DEVANAGARI_NUKTA:
                return False
        elif cp == DEVANAGARI_NUKTA:
            if prev not in DEVANAGARI_CONSONANTS:
                return False
        prev = cp
    return has_letter


def parse_hunspell_aff(path: Path) -> Tuple[Dict[str, List[Tuple[str, str, str]]], Dict[str, List[Tuple[str, str, str]]]]:
    pfx: Dict[str, List[Tuple[str, str, str]]] = {}
    sfx: Dict[str, List[Tuple[str, str, str]]] = {}
    with path.open("r", encoding="utf-8") as f:
        for raw_line in f:
            line = raw_line.strip()
            if not line or line.startswith("#"):
                continue
            parts = line.split()
            if len(parts) < 5 or parts[0] not in ("PFX", "SFX"):
                continue
            kind, flag, strip_str, add_str, cond = parts[0], parts[1], parts[2], parts[3], parts[4]
            if strip_str in ("Y", "N") and add_str.isdigit():
                continue
            strip_clean = "" if strip_str == "0" else strip_str
            add_base = add_str.split("/")[0]
            add_clean = "" if add_base == "0" else add_base
            target = pfx if kind == "PFX" else sfx
            target.setdefault(flag, []).append((strip_clean, add_clean, cond))
    return pfx, sfx


def apply_sfx_rule(root: str, strip_str: str, add_str: str, cond: str) -> Optional[str]:
    if cond != "." and not re.search(cond + "$", root):
        return None
    if strip_str and not root.endswith(strip_str):
        return None
    stem = root[: -len(strip_str)] if strip_str else root
    return stem + add_str


def apply_pfx_rule(root: str, strip_str: str, add_str: str, cond: str) -> Optional[str]:
    if cond != "." and not re.search("^" + cond, root):
        return None
    if strip_str and not root.startswith(strip_str):
        return None
    stem = root[len(strip_str) :] if strip_str else root
    return add_str + stem


def clamp_freq(freq: int) -> int:
    return max(1, min(255, int(freq)))


def load_blocklist(paths: Sequence[Path]) -> Set[str]:
    blocked: Set[str] = set()
    for p in paths:
        with p.open("r", encoding="utf-8") as f:
            for raw in f:
                s = raw.replace("\ufeff", "").strip()
                if not s or s.startswith("#"):
                    continue
                token = s.split("\t")[0].strip()
                if not token:
                    continue
                blocked.add(unicodedata.normalize("NFC", token))
                blocked.add(token.lower())
    return blocked


def load_extra_nepali(paths: Sequence[Path]) -> List[Tuple[str, Optional[int], int]]:
    """Loads custom Nepali .tsv (word[\\tfreq[\\tflags]]) or .txt (word per line) entries."""
    items: List[Tuple[str, Optional[int], int]] = []
    for p in paths:
        is_tsv = p.suffix.lower() == ".tsv"
        with p.open("r", encoding="utf-8") as f:
            for raw in f:
                s = raw.replace("\ufeff", "").strip()
                if not s or s.startswith("#"):
                    continue
                if is_tsv or "\t" in s:
                    cols = s.split("\t")
                    word = normalize_nepali_word(cols[0])
                    freq: Optional[int] = None
                    flags = FLAG_NONE
                    if len(cols) >= 2 and cols[1].strip():
                        freq = clamp_freq(int(cols[1].strip()))
                    if len(cols) >= 3 and cols[2].strip():
                        flags = int(cols[2].strip())
                else:
                    word = normalize_nepali_word(s)
                    freq = None
                    flags = FLAG_NONE
                if is_valid_devanagari_word(word):
                    items.append((word, freq, flags))
    return items


def build_nepali_dictionary(
    dic_path: Path,
    aff_path: Path,
    max_words: int,
    extra_paths: Sequence[Path],
    blocklist: Set[str],
) -> Tuple[List[Tuple[str, int, int]], Dict[str, int]]:
    _, sfx_rules = parse_hunspell_aff(aff_path)

    # 1. Parse all valid NFC roots from ne_NP.dic, merging flags across duplicate lines
    roots: Dict[str, Set[str]] = {}
    raw_dic_entries = 0
    rejected_dic_entries = 0
    with dic_path.open("r", encoding="utf-8") as f:
        lines = f.read().splitlines()
    for raw_line in lines[1:]:
        s = raw_line.replace("\ufeff", "").strip()
        if not s:
            continue
        raw_dic_entries += 1
        token = s.split()[0]
        if "/" in token:
            raw_root, raw_flags = token.split("/", 1)
            flags = [fl.strip() for fl in raw_flags.split(",") if fl.strip()]
        else:
            raw_root, flags = token, []
        word = normalize_nepali_word(raw_root)
        if not is_valid_devanagari_word(word):
            rejected_dic_entries += 1
            continue
        roots.setdefault(word, set()).update(flags)

    # Word state: word -> [freq, flags]
    lexicon: Dict[str, List[int]] = {}

    def set_word(w: str, freq: int, flags: int = FLAG_NONE) -> None:
        freq = clamp_freq(freq)
        if w in lexicon:
            if freq > lexicon[w][0]:
                lexicon[w][0] = freq
            lexicon[w][1] |= flags
        else:
            lexicon[w] = [freq, flags]

    # Seed all valid MPP roots with baseline provisional frequencies
    for root, rflags in roots.items():
        if root.endswith("\u094d") and "1" in rflags:
            # Bare halanta verb stem (e.g. अँचेट्): keep for completeness, rank below conjugated forms
            base_freq = 108
        else:
            # Shorter everyday words get modest natural preference over very long compounds
            char_len = len(root)
            if char_len <= 4:
                base_freq = 152
            elif char_len <= 7:
                base_freq = 144
            elif char_len <= 10:
                base_freq = 136
            else:
                base_freq = 130
        set_word(root, base_freq, FLAG_NONE)

    root_count = len(lexicon)

    # 2. Seed audited Akshar living-Nepali essentials (e.g. तपाईं, गर्नुहोस्, खान्छ, पिउनु)
    living_added = 0
    for word, lflags in NEPALI_LIVING_ESSENTIALS:
        nw = normalize_nepali_word(word)
        if is_valid_devanagari_word(nw):
            was_new = nw not in lexicon
            base = 172 if (lflags & FLAG_VARIANT) else 192
            set_word(nw, base, lflags)
            if was_new:
                living_added += 1

    # 3. Deterministic 4-tier Hunspell SFX expansion capped cleanly at max_words
    affix_added = 0

    def try_add_expanded(cand_raw: str, freq: int) -> bool:
        nonlocal affix_added
        if len(lexicon) >= max_words:
            return False
        cand = normalize_nepali_word(cand_raw)
        if not is_valid_devanagari_word(cand):
            return False
        if cand in lexicon:
            if freq > lexicon[cand][0]:
                lexicon[cand][0] = freq
            return False
        lexicon[cand] = [clamp_freq(freq), FLAG_NONE]
        affix_added += 1
        return True

    sorted_roots = sorted(roots.keys())

    # Tier 1: All closed-class pronoun / demonstrative / irregular verb / adjective flags
    for root in sorted_roots:
        for fl in sorted(roots[root] & NEPALI_CLOSED_CLASS_FLAGS, key=int):
            for strip_s, add_s, cond in sfx_rules.get(fl, ()):
                cand = apply_sfx_rule(root, strip_s, add_s, cond)
                if cand is not None:
                    freq = 176 if fl in ("2", "6", "7", "10", "11", "13") else 164
                    try_add_expanded(cand, freq)

    # Tier 2: Curated everyday core Nepali roots -> full priority suffix set
    for root in sorted(NEPALI_CORE_EXPANSION_ROOTS):
        if root not in roots:
            continue
        for fl in sorted(roots[root], key=int):
            for strip_s, add_s, cond in sfx_rules.get(fl, ()):
                if add_s not in NEPALI_PRIORITY_SUFFIXES:
                    continue
                cand = apply_sfx_rule(root, strip_s, add_s, cond)
                if cand is not None:
                    try_add_expanded(cand, 184)

    # Tier 3a: All Flag 1 verb stems -> core conjugation suffixes
    for root in sorted_roots:
        if "1" not in roots[root]:
            continue
        for strip_s, add_s, cond in sfx_rules.get("1", ()):
            if add_s not in NEPALI_FLAG1_CORE_SUFFIXES:
                continue
            cand = apply_sfx_rule(root, strip_s, add_s, cond)
            if cand is not None:
                try_add_expanded(cand, 128)

    # Tier 3b: All Flag 8 & 9 verb stems -> infinitive (-नु) & participle (-ने)
    for root in sorted_roots:
        if len(lexicon) >= max_words:
            break
        for fl in ("8", "9"):
            if fl not in roots[root]:
                continue
            for strip_s, add_s, cond in sfx_rules.get(fl, ()):
                if add_s not in NEPALI_VERB89_BASE_SUFFIXES:
                    continue
                cand = apply_sfx_rule(root, strip_s, add_s, cond)
                if cand is not None:
                    try_add_expanded(cand, 125)

    # Tier 4: Compact everyday Flag 18 (plural -हरू) & Flag 15 (case -को/-मा/-ले/-लाई) nouns
    # Sorted deterministically by (len(root), root) to favor high-utility everyday nouns first.
    noun_candidates = [
        r for r in sorted_roots
        if ("18" in roots[r] or "15" in roots[r]) and not r.endswith("\u094d") and len(r) <= 10
    ]
    noun_candidates.sort(key=lambda w: (len(w), w))

    for suffix_idx, target_suffix in enumerate(NEPALI_NOUN_TIER4_SUFFIXES):
        if len(lexicon) >= max_words:
            break
        freq = max(116, 124 - suffix_idx)
        for root in noun_candidates:
            if len(lexicon) >= max_words:
                break
            fl = "18" if target_suffix == "हरू" else "15"
            if fl not in roots[root]:
                continue
            for strip_s, add_s, cond in sfx_rules.get(fl, ()):
                if add_s != target_suffix:
                    continue
                cand = apply_sfx_rule(root, strip_s, add_s, cond)
                if cand is not None:
                    try_add_expanded(cand, freq)

    # If still under max_words, fill remaining slots with Tier 3c Flag 8/9 extra verb forms
    if len(lexicon) < max_words:
        for root in sorted_roots:
            if len(lexicon) >= max_words:
                break
            for fl in ("8", "9"):
                if fl not in roots[root]:
                    continue
                for strip_s, add_s, cond in sfx_rules.get(fl, ()):
                    if add_s not in NEPALI_VERB89_EXTRA_SUFFIXES:
                        continue
                    cand = apply_sfx_rule(root, strip_s, add_s, cond)
                    if cand is not None:
                        try_add_expanded(cand, 118)

    # 4. Apply provisional everyday frequency tiers (deterministic descending gradient)
    for idx, word in enumerate(NEPALI_TOP_FREQ_TIER1):
        nw = normalize_nepali_word(word)
        if nw in lexicon:
            # 255 down to 232 across Tier 1
            score = max(232, 255 - (idx // 5))
            lexicon[nw][0] = max(lexicon[nw][0], score)

    for idx, word in enumerate(NEPALI_TOP_FREQ_TIER2):
        nw = normalize_nepali_word(word)
        if nw in lexicon:
            # 230 down to 196 across Tier 2
            score = max(196, 230 - (idx // 8))
            lexicon[nw][0] = max(lexicon[nw][0], score)

    # 5. Merge any user/community --extra-nepali files (override explicit TSV freq or boost TXT)
    extra_added = 0
    extra_updated = 0
    for word, explicit_freq, extra_flags in load_extra_nepali(extra_paths):
        if word in lexicon:
            if explicit_freq is not None:
                lexicon[word][0] = explicit_freq
            else:
                lexicon[word][0] = max(lexicon[word][0], 210)
            lexicon[word][1] |= extra_flags
            extra_updated += 1
        else:
            lexicon[word] = [explicit_freq if explicit_freq is not None else 210, extra_flags]
            extra_added += 1

    # 6. Apply optional --blocklist (sets FLAG_OFFENSIVE bit 1 without deleting)
    flagged_offensive = 0
    for word in lexicon:
        if word in blocklist:
            lexicon[word][1] |= FLAG_OFFENSIVE
        if lexicon[word][1] & FLAG_OFFENSIVE:
            flagged_offensive += 1

    rows = [(w, meta[0], meta[1]) for w, meta in lexicon.items()]
    rows.sort(key=lambda item: (-item[1], item[0]))

    stats = {
        "raw_dic_entries": raw_dic_entries,
        "rejected_dic_entries": rejected_dic_entries,
        "unique_valid_roots": root_count,
        "affix_expanded_words": affix_added,
        "living_essentials_added": living_added,
        "extra_nepali_added": extra_added,
        "extra_nepali_updated": extra_updated,
        "flagged_offensive_words": flagged_offensive,
        "total_words": len(rows),
    }
    return rows, stats


def build_english_dictionary(
    dic_path: Path,
    aff_path: Path,
    max_words: int,
    blocklist: Set[str],
) -> Tuple[List[Tuple[str, int, int]], Dict[str, int], Dict[str, int]]:
    pfx_rules, sfx_rules = parse_hunspell_aff(aff_path)

    # 1. Parse en_US.dic (merging flags per exact case form, tracking NOSUGGEST '!')
    raw_entries: List[Tuple[str, str, bool]] = []
    raw_dic_entries = 0
    rejected_dic_entries = 0
    with dic_path.open("r", encoding="utf-8") as f:
        lines = f.read().splitlines()

    for raw_line in lines[1:]:
        s = raw_line.replace("\ufeff", "").strip()
        if not s:
            continue
        raw_dic_entries += 1
        token = s.split()[0]
        if "/" in token:
            root, flags = token.split("/", 1)
        else:
            root, flags = token, ""
        # Skip ONLYINCOMPOUND ('c') entries and non-alphabetic entries (e.g. 0th, 1st)
        if "c" in flags or not ENGLISH_WORD_RE.match(root):
            rejected_dic_entries += 1
            continue
        is_nosuggest = "!" in flags
        raw_entries.append((root, flags, is_nosuggest))

    # Case-insensitive map: lower_key -> [display_word, freq, flags, is_root]
    # Prefer lowercase display whenever a lowercase form exists; preserve proper-case otherwise.
    lexicon: Dict[str, List[object]] = {}

    def upsert(word: str, freq: int, flags: int, is_root: bool) -> bool:
        key = word.lower()
        freq = clamp_freq(freq)
        if key in lexicon:
            cur_disp, cur_freq, cur_flags, cur_root = lexicon[key]
            # Prefer lowercase display over capitalized if lowercase is seen (except pronoun 'I' and I'm/I've/I'll/I'd)
            if key not in ("i", "i'm", "i've", "i'll", "i'd") and word == key and cur_disp != key:
                lexicon[key][0] = word
            if freq > int(cur_freq):
                lexicon[key][1] = freq
            lexicon[key][2] = int(cur_flags) | flags
            lexicon[key][3] = bool(cur_root) or is_root
            return False
        display = word
        if key in ("i", "i'm", "i've", "i'll", "i'd"):
            display = "I" + key[1:]
        lexicon[key] = [display, freq, flags, is_root]
        return True

    # Seed all valid SCOWL roots (skipping bare 1-char Hunspell munch stems other than a/I)
    for root, _flags, is_nosuggest in raw_entries:
        if len(root) == 1 and root not in SINGLE_CHAR_ENGLISH_WORDS:
            continue
        fl = FLAG_OFFENSIVE if is_nosuggest else FLAG_NONE
        if len(root) <= 5:
            base_freq = 148
        elif len(root) <= 8:
            base_freq = 140
        elif len(root) <= 12:
            base_freq = 132
        else:
            base_freq = 124
        # Slight penalty for proper-only / hyphenated entries unless boosted later
        if root[0].isupper() and root not in ("I", "I'm", "I've", "I'll", "I'd"):
            base_freq -= 4
        if "-" in root:
            base_freq -= 4
        upsert(root, base_freq, fl, is_root=True)

    root_count = len(lexicon)

    # 2. Expand SCOWL en_US.aff rules into candidate pool
    # Key: lower -> (display, priority_score, flags)
    top_wanted = set(ENGLISH_TOP_TIER1) | set(ENGLISH_TOP_TIER2)
    expanded_candidates: Dict[str, Tuple[str, int, int]] = {}

    def record_expanded(word: str, prio: int, fl: int) -> None:
        if not ENGLISH_WORD_RE.match(word):
            return
        key = word.lower()
        if key in lexicon:
            # Prefer lowercase display when an inflected lowercase form collides with an acronym/symbol root (e.g. As->as, US->us)
            if key not in ("i", "i'm", "i've", "i'll", "i'd") and word == key and lexicon[key][0] != key:
                lexicon[key][0] = word
            # Propagate offensive flag if derived from NOSUGGEST root
            if fl:
                lexicon[key][2] = int(lexicon[key][2]) | fl
            return
        cur = expanded_candidates.get(key)
        if cur is None:
            disp = ("I" + key[1:]) if key in ("i", "i'm", "i've", "i'll", "i'd") else word
            expanded_candidates[key] = (disp, prio, fl)
        else:
            cur_disp, cur_prio, cur_fl = cur
            disp = word if (word == key and cur_disp != key) else cur_disp
            expanded_candidates[key] = (disp, max(cur_prio, prio), cur_fl | fl)

    for root, flags, is_nosuggest in raw_entries:
        fl_bits = FLAG_OFFENSIVE if is_nosuggest else FLAG_NONE
        r_low = root.lower()
        is_munch_short = len(root) <= 2

        for fch in flags:
            if fch in sfx_rules:
                if fch == "M" and r_low not in ENGLISH_ALLOWED_M_ROOTS:
                    continue
                for strip_s, add_s, cond in sfx_rules[fch]:
                    cand = apply_sfx_rule(root, strip_s, add_s, cond)
                    if cand is None or not ENGLISH_WORD_RE.match(cand):
                        continue
                    c_low = cand.lower()
                    if c_low in top_wanted:
                        prio = 185
                    elif is_munch_short:
                        prio = 160
                    elif fch in ("S", "D", "G"):
                        prio = 142 - min(20, len(cand))
                    elif fch in ("R", "T", "Y"):
                        prio = 134 - min(20, len(cand))
                    else:
                        prio = 122 - min(15, len(cand))
                    record_expanded(cand, prio, fl_bits)
            elif fch in pfx_rules:
                for strip_s, add_s, cond in pfx_rules[fch]:
                    cand = apply_pfx_rule(root, strip_s, add_s, cond)
                    if cand is None or not ENGLISH_WORD_RE.match(cand):
                        continue
                    c_low = cand.lower()
                    if c_low in top_wanted:
                        prio = 185
                    elif is_munch_short:
                        prio = 158
                    else:
                        prio = 128 - min(18, len(cand))
                    record_expanded(cand, prio, fl_bits)

    # Select top SCOWL-expanded inflections up to max_words deterministically
    remaining_budget = max(0, max_words - len(lexicon))
    ranked_expanded = sorted(
        expanded_candidates.items(),
        key=lambda kv: (-kv[1][1], len(kv[0]), kv[0]),
    )
    affix_added = 0
    for _key, (disp, prio, fl_bits) in ranked_expanded[:remaining_budget]:
        if upsert(disp, min(145, prio), fl_bits, is_root=False):
            affix_added += 1

    # 3. Boost everyday high-frequency English words (strictly words present in SCOWL!)
    for idx, word in enumerate(ENGLISH_TOP_TIER1):
        key = word.lower()
        if key in lexicon:
            # 255 down to 220 across Tier 1
            score = max(220, 255 - (idx // 8))
            lexicon[key][1] = max(int(lexicon[key][1]), score)

    for idx, word in enumerate(ENGLISH_TOP_TIER2):
        key = word.lower()
        if key in lexicon:
            # 218 down to 180 across Tier 2
            score = max(180, 218 - (idx // 8))
            lexicon[key][1] = max(int(lexicon[key][1]), score)

    # 4. Apply optional --blocklist (bit 1 = FLAG_OFFENSIVE)
    flagged_offensive = 0
    for key, meta in lexicon.items():
        if key in blocklist or str(meta[0]) in blocklist:
            meta[2] = int(meta[2]) | FLAG_OFFENSIVE
        if int(meta[2]) & FLAG_OFFENSIVE:
            flagged_offensive += 1

    rows: List[Tuple[str, int, int]] = [
        (str(meta[0]), int(meta[1]), int(meta[2]))
        for meta in lexicon.values()
    ]
    rows.sort(key=lambda item: (-item[1], item[0]))

    # Legacy FlorisBoard LatinLanguageProvider data.json map: lowercase keys, 1..255 int freq,
    # excluding NOSUGGEST/offensive flagged words since Map<String, Int> has no flags column.
    data_json_map: Dict[str, int] = {}
    for disp, freq, fl_bits in rows:
        if fl_bits & FLAG_OFFENSIVE:
            continue
        low = disp.lower()
        if low not in data_json_map:
            data_json_map[low] = freq

    stats = {
        "raw_dic_entries": raw_dic_entries,
        "rejected_dic_entries": rejected_dic_entries,
        "unique_valid_roots": root_count,
        "affix_expanded_words": affix_added,
        "flagged_offensive_words": flagged_offensive,
        "total_words": len(rows),
        "data_json_words": len(data_json_map),
    }
    return rows, data_json_map, stats


def build_nepali_bigrams(paths: Sequence[Path]) -> List[Tuple[str, str, int]]:
    merged: Dict[Tuple[str, str], int] = {}
    for p in paths:
        with p.open("r", encoding="utf-8") as f:
            for raw in f:
                s = raw.replace("\ufeff", "").strip()
                if not s or s.startswith("#"):
                    continue
                cols = s.split("\t")
                if len(cols) < 3:
                    continue
                w1 = normalize_nepali_word(cols[0])
                w2 = normalize_nepali_word(cols[1])
                if not (is_valid_devanagari_word(w1) and is_valid_devanagari_word(w2)):
                    continue
                freq = clamp_freq(int(cols[2].strip()))
                key = (w1, w2)
                if key not in merged or freq > merged[key]:
                    merged[key] = freq
    rows = [(k[0], k[1], v) for k, v in merged.items()]
    rows.sort(key=lambda item: (-item[2], item[0], item[1]))
    return rows


def build_nepali_trigrams(paths: Sequence[Path]) -> List[Tuple[str, str, str, int]]:
    """Loads optional Nepali trigrams (prev_prev\\tprev\\tnext\\tweight), deduplicating deterministically."""
    merged: Dict[Tuple[str, str, str], int] = {}
    for p in paths:
        with p.open("r", encoding="utf-8") as f:
            for raw in f:
                s = raw.replace("\ufeff", "").strip()
                if not s or s.startswith("#"):
                    continue
                cols = s.split("\t")
                if len(cols) < 4:
                    continue
                w1 = normalize_nepali_word(cols[0])
                w2 = normalize_nepali_word(cols[1])
                w3 = normalize_nepali_word(cols[2])
                if not (
                    is_valid_devanagari_word(w1)
                    and is_valid_devanagari_word(w2)
                    and is_valid_devanagari_word(w3)
                ):
                    continue
                weight = clamp_freq(int(cols[3].strip()))
                key = (w1, w2, w3)
                if key not in merged or weight > merged[key]:
                    merged[key] = weight
    rows = [(k[0], k[1], k[2], v) for k, v in merged.items()]
    rows.sort(key=lambda item: (-item[3], item[0], item[1], item[2]))
    return rows


def build_nepali_romanized(paths: Sequence[Path]) -> List[Tuple[str, int, List[str]]]:
    """Loads optional Nepali Romanized alias files (akshar_romanized_v1.tsv or 2-col TSV).

    Supported row layouts:
      - 3 columns: nepali_word<TAB>frequency<TAB>alias1,alias2,... (akshar-romanized-v1)
      - 2 columns: nepali_word<TAB>alias1|alias2|alias3 (comma/pipe/semicolon delimited; default freq=128)
    """
    merged: Dict[str, Tuple[int, Set[str]]] = {}
    for p in paths:
        with p.open("r", encoding="utf-8") as f:
            for raw in f:
                s = raw.replace("\ufeff", "").strip()
                if not s or s.startswith("#"):
                    continue
                cols = s.split("\t")
                if len(cols) < 2:
                    continue
                word = normalize_nepali_word(cols[0])
                if not is_valid_devanagari_word(word):
                    continue
                if len(cols) >= 3 and cols[1].strip().isdigit():
                    freq = clamp_freq(int(cols[1].strip()))
                    raw_aliases = cols[2]
                else:
                    freq = 128
                    raw_aliases = cols[1]
                    if len(cols) >= 3 and cols[2].strip().isdigit():
                        freq = clamp_freq(int(cols[2].strip()))
                aliases: Set[str] = set()
                for tok in re.split(r"[,|;]", raw_aliases):
                    a = tok.strip().lower()
                    if a and ROMANIZED_ALIAS_RE.match(a):
                        aliases.add(a)
                if not aliases:
                    continue
                if word in merged:
                    prev_freq, prev_aliases = merged[word]
                    merged[word] = (max(prev_freq, freq), prev_aliases | aliases)
                else:
                    merged[word] = (freq, aliases)
    rows = [(w, meta[0], sorted(meta[1])) for w, meta in merged.items()]
    rows.sort(key=lambda item: (-item[1], item[0]))
    return rows


def write_tsv(path: Path, header: str, rows: Iterable[Tuple[str, int, int]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as f:
        f.write(header + "\n")
        for word, freq, flags in rows:
            f.write(f"{word}\t{freq}\t{flags}\n")


def write_bigram_tsv(path: Path, header: str, rows: Iterable[Tuple[str, str, int]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as f:
        f.write(header + "\n")
        for w1, w2, freq in rows:
            f.write(f"{w1}\t{w2}\t{freq}\n")


def write_trigram_tsv(path: Path, header: str, rows: Iterable[Tuple[str, str, str, int]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as f:
        f.write(header + "\n")
        for w1, w2, w3, weight in rows:
            f.write(f"{w1}\t{w2}\t{w3}\t{weight}\n")


def write_romanized_tsv(path: Path, header: str, rows: Iterable[Tuple[str, int, Sequence[str]]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as f:
        f.write(header + "\n")
        for word, freq, aliases in rows:
            f.write(f"{word}\t{freq}\t{','.join(aliases)}\n")


def write_json_pretty(path: Path, obj: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def write_data_json_compact(path: Path, data_map: Dict[str, int]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as f:
        json.dump(data_map, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")


def verify_outputs(output_dir: Path) -> int:
    errors: List[str] = []

    for locale, tsv_name, expected_header, required_extras in (
        (
            "ne_NP",
            "akshar_ne_v1.tsv",
            "# akshar-dict-v1 locale=ne-NP license=LGPL-2.1-data",
            ["README_ne_NP.txt", "LICENSE_LGPL-2.1.txt"],
        ),
        (
            "en_US",
            "akshar_en_v1.tsv",
            "# akshar-dict-v1 locale=en-US license=SCOWL-Permissive",
            ["README_en_US.txt"],
        ),
    ):
        locale_dir = output_dir / locale
        prov_path = locale_dir / "PROVENANCE.json"
        if not prov_path.exists():
            errors.append(f"Missing {prov_path}")
            continue

        prov = json.loads(prov_path.read_text(encoding="utf-8"))
        outputs_meta = prov.get("outputs", {})
        if not outputs_meta:
            errors.append(f"{prov_path} missing 'outputs' checksum table")

        for rel_key, meta in outputs_meta.items():
            # Relative keys may point to sibling data.json via ../data.json
            target = (locale_dir / rel_key).resolve()
            if not target.exists():
                errors.append(f"Missing output referenced in {prov_path}: {target}")
                continue
            actual_sha = sha256_file(target)
            expected_sha = meta.get("sha256")
            if actual_sha != expected_sha:
                errors.append(
                    f"SHA-256 mismatch for {target}: actual={actual_sha}, provenance={expected_sha}"
                )

        for extra_name in required_extras:
            if not (locale_dir / extra_name).exists():
                errors.append(f"Missing required license/attribution file: {locale_dir / extra_name}")

        tsv_path = locale_dir / tsv_name
        if tsv_path.exists():
            with tsv_path.open("r", encoding="utf-8") as f:
                header = f.readline().rstrip("\n")
                if header != expected_header:
                    errors.append(f"Header mismatch in {tsv_path}: {header!r} != {expected_header!r}")
                prev_sort_key: Optional[Tuple[int, str]] = None
                seen: Set[str] = set()
                for lineno, line in enumerate(f, start=2):
                    line = line.rstrip("\n")
                    parts = line.split("\t")
                    if len(parts) != 3:
                        errors.append(f"{tsv_path}:{lineno}: expected 3 columns, got {len(parts)}")
                        break
                    w, freq_s, flags_s = parts
                    freq = int(freq_s)
                    flags = int(flags_s)
                    if not (1 <= freq <= 255) or flags < 0:
                        errors.append(f"{tsv_path}:{lineno}: invalid freq/flags ({freq}, {flags})")
                        break
                    if w in seen:
                        errors.append(f"{tsv_path}:{lineno}: duplicate entry {w!r}")
                        break
                    seen.add(w)
                    sort_key = (-freq, w)
                    if prev_sort_key is not None and sort_key < prev_sort_key:
                        errors.append(f"{tsv_path}:{lineno}: unsorted entry {w!r}")
                        break
                    prev_sort_key = sort_key
                    if locale == "ne_NP":
                        if w != unicodedata.normalize("NFC", w) or not is_valid_devanagari_word(w):
                            errors.append(f"{tsv_path}:{lineno}: invalid Devanagari/NFC word {w!r}")
                            break
                    elif locale == "en_US":
                        if not ENGLISH_WORD_RE.match(w):
                            errors.append(f"{tsv_path}:{lineno}: invalid English word {w!r}")
                            break

        if locale == "ne_NP":
            rom_path = locale_dir / "akshar_ne_romanized_v1.tsv"
            if rom_path.exists():
                with rom_path.open("r", encoding="utf-8") as f:
                    r_hdr = f.readline().rstrip("\n")
                    if not r_hdr.startswith("# akshar-romanized-v1 "):
                        errors.append(f"Header mismatch in {rom_path}: {r_hdr!r}")
                    r_prev: Optional[Tuple[int, str]] = None
                    r_seen: Set[str] = set()
                    for lineno, line in enumerate(f, start=2):
                        parts = line.rstrip("\n").split("\t")
                        if len(parts) != 3:
                            errors.append(f"{rom_path}:{lineno}: expected 3 columns, got {len(parts)}")
                            break
                        w, freq_s, aliases_s = parts
                        freq = int(freq_s)
                        if not (1 <= freq <= 255) or w != unicodedata.normalize("NFC", w) or not is_valid_devanagari_word(w):
                            errors.append(f"{rom_path}:{lineno}: invalid word or frequency ({w!r}, {freq})")
                            break
                        if not aliases_s or any(not ROMANIZED_ALIAS_RE.match(a) for a in aliases_s.split(",")):
                            errors.append(f"{rom_path}:{lineno}: invalid aliases {aliases_s!r}")
                            break
                        if w in r_seen:
                            errors.append(f"{rom_path}:{lineno}: duplicate entry {w!r}")
                            break
                        r_seen.add(w)
                        sk = (-freq, w)
                        if r_prev is not None and sk < r_prev:
                            errors.append(f"{rom_path}:{lineno}: unsorted entry {w!r}")
                            break
                        r_prev = sk

            tri_path = locale_dir / "akshar_ne_trigrams_v1.tsv"
            if tri_path.exists():
                with tri_path.open("r", encoding="utf-8") as f:
                    t_hdr = f.readline().rstrip("\n")
                    if not t_hdr.startswith("# akshar-trigrams-v1 "):
                        errors.append(f"Header mismatch in {tri_path}: {t_hdr!r}")
                    t_prev: Optional[Tuple[int, str, str, str]] = None
                    t_seen: Set[Tuple[str, str, str]] = set()
                    for lineno, line in enumerate(f, start=2):
                        parts = line.rstrip("\n").split("\t")
                        if len(parts) != 4:
                            errors.append(f"{tri_path}:{lineno}: expected 4 columns, got {len(parts)}")
                            break
                        w1, w2, w3, wt_s = parts
                        wt = int(wt_s)
                        if not (1 <= wt <= 255) or not all(
                            tok == unicodedata.normalize("NFC", tok) and is_valid_devanagari_word(tok)
                            for tok in (w1, w2, w3)
                        ):
                            errors.append(f"{tri_path}:{lineno}: invalid trigram or weight")
                            break
                        key3 = (w1, w2, w3)
                        if key3 in t_seen:
                            errors.append(f"{tri_path}:{lineno}: duplicate trigram {key3!r}")
                            break
                        t_seen.add(key3)
                        sk3 = (-wt, w1, w2, w3)
                        if t_prev is not None and sk3 < t_prev:
                            errors.append(f"{tri_path}:{lineno}: unsorted trigram {key3!r}")
                            break
                        t_prev = sk3

            akd_path = locale_dir / "akshar_ne_v1.akd"
            if not akd_path.exists():
                errors.append(f"Missing required binary lexicon: {akd_path}")
            else:
                try:
                    akd_info = akd_compiler.verify_akd(akd_path)
                    expected_akd_words = prov.get("outputs", {}).get("akshar_ne_v1.akd", {}).get("entries")
                    if expected_akd_words is not None and akd_info["word_count"] != expected_akd_words:
                        errors.append(
                            f"{akd_path}: word_count {akd_info['word_count']} != provenance akd entries {expected_akd_words}"
                        )
                except Exception as exc:
                    errors.append(f"AKD verification failed for {akd_path}: {exc}")

    data_json_path = output_dir / "data.json"
    if not data_json_path.exists():
        errors.append(f"Missing {data_json_path}")
    else:
        data_obj = json.loads(data_json_path.read_text(encoding="utf-8"))
        if not isinstance(data_obj, dict) or len(data_obj) < 35000:
            errors.append(f"{data_json_path} expected >=35000 word entries")

    if errors:
        for err in errors:
            print(f"[VERIFY FAIL] {err}", file=sys.stderr)
        return 1

    print(f"[VERIFY OK] All dictionary assets and PROVENANCE.json SHA-256 checksums verified in {output_dir}")
    return 0


def parse_args(argv: Optional[Sequence[str]] = None) -> argparse.Namespace:
    script_dir = Path(__file__).resolve().parent
    parser = argparse.ArgumentParser(
        description="Build and verify reproducible Akshar Nepali & English dictionary assets."
    )
    parser.add_argument(
        "--sources",
        type=Path,
        default=script_dir / "sources.json",
        help="Path to pinned sources.json manifest.",
    )
    parser.add_argument(
        "--cache-dir",
        type=Path,
        default=Path("/tmp/akshar-dict-cache"),
        help="External cache directory for raw downloaded upstream files (default: /tmp/akshar-dict-cache).",
    )
    parser.add_argument(
        "--extra-nepali",
        type=Path,
        action="append",
        default=[],
        help="Repeatable path to extra Nepali .tsv (word\\tfreq\\tflags) or .txt wordlist to merge.",
    )
    parser.add_argument(
        "--extra-bigrams",
        type=Path,
        action="append",
        default=[],
        help="Repeatable path to optional Nepali bigram .tsv (word1\\tword2\\tfreq) to merge.",
    )
    parser.add_argument(
        "--extra-trigrams",
        type=Path,
        action="append",
        default=[],
        help="Repeatable path to optional Nepali trigram .tsv (word1\\tword2\\tword3\\tweight) to merge.",
    )
    parser.add_argument(
        "--extra-romanized",
        type=Path,
        action="append",
        default=[],
        help=(
            "Repeatable path to optional Nepali Romanized alias .tsv "
            "(nepali_word\\tfreq\\talias1,alias2,... or nepali_word\\talias1|alias2) to merge."
        ),
    )
    parser.add_argument(
        "--blocklist",
        type=Path,
        action="append",
        default=[],
        help="Repeatable path to blocklist file; marks matching entries with bit 1 (FLAG_OFFENSIVE).",
    )
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=Path("app/src/main/assets/ime/dict"),
        help="Output dictionary assets directory (default: app/src/main/assets/ime/dict).",
    )
    parser.add_argument(
        "--max-nepali",
        type=int,
        default=50000,
        help="Target maximum unique Nepali words before --extra-nepali merges (default: 50000).",
    )
    parser.add_argument(
        "--max-english",
        type=int,
        default=58000,
        help="Target maximum unique English words (default: 58000).",
    )
    parser.add_argument(
        "--no-download",
        action="store_true",
        help="Require cached upstream inputs without network requests.",
    )
    parser.add_argument(
        "--verify-only",
        action="store_true",
        help="Verify generated assets & PROVENANCE.json SHA-256 checksums without downloading or rebuilding.",
    )
    parser.add_argument(
        "--rebuild-akd-only",
        action="store_true",
        help="Recompile akshar_ne_v1.akd from existing akshar_ne_v1.tsv and tools/dict-pipeline/sources/nepali_extended/ without downloading upstream Hunspell files.",
    )
    parser.add_argument(
        "--foss-only",
        action="store_true",
        help=(
            "Build pure-FOSS akshar_ne_v1.akd strictly from verified open-licensed datasets "
            "(MPP ne_NP LGPL-2.1-only + Leipzig CC-BY-4.0 frequencies/bigrams), excluding "
            "unknown-license extended headwords for official F-Droid.org source builds."
        ),
    )
    return parser.parse_args(argv)


def _extended_source_paths() -> Dict[str, Path]:
    ext_dir = _PIPELINE_DIR / "sources" / "nepali_extended"
    return {
        "headwords": ext_dir / "extended_headwords.txt.gz",
        "definition_words": ext_dir / "extended_definition_words.txt.gz",
        "compounds": ext_dir / "extended_compounds.txt.gz",
        "mwes": ext_dir / "extended_mwe.txt.gz",
        "leipzig_freq": ext_dir / "leipzig_nep_news_2020_100k_freq.tsv.gz",
        "leipzig_bigrams": ext_dir / "leipzig_nep_news_2020_100k_bigrams.tsv.gz",
    }


def compile_public_nepali_akd(
    ne_dir: Path,
    ne_tsv_path: Path,
    extra_bigram_path: Optional[Path] = None,
    foss_only: bool = False,
) -> Tuple[Dict[str, object], Dict[str, object]]:
    """Compiles ne_NP/akshar_ne_v1.akd from MPP LGPL-2.1 base + Leipzig CC-BY-4.0 (and optional extended words)."""
    ext = _extended_source_paths()
    if foss_only:
        ext_words: List[Path] = []
        ext_compounds: List[Path] = []
        ext_mwes: List[Path] = []
        prov_tag = "akshar_ne_v1-foss;base=mpp-ne-np-lgpl2.1;freq=leipzig-nep-news-2020-100k-cc-by-4.0"
    else:
        ext_words = [ext[k] for k in ("headwords", "definition_words") if ext[k].is_file()]
        ext_compounds = [ext["compounds"]] if ext["compounds"].is_file() else []
        ext_mwes = [ext["mwes"]] if ext["mwes"].is_file() else []
        prov_tag = (
            "akshar_ne_v1;base=mpp-ne-np-lgpl2.1;"
            "extended=headwords+definition-words-only;freq=leipzig-nep-news-2020-100k-cc-by-4.0"
        )
    corpus_freqs = [ext["leipzig_freq"]] if ext["leipzig_freq"].is_file() else []
    bigrams: List[Path] = []
    if ext["leipzig_bigrams"].is_file():
        bigrams.append(ext["leipzig_bigrams"])
    if extra_bigram_path is not None:
        bigrams.append(extra_bigram_path)

    ne_akd_path = ne_dir / "akshar_ne_v1.akd"
    akd_stats = akd_compiler.compile_akd_from_files(
        output_path=ne_akd_path,
        base_tsv=ne_tsv_path,
        extended_words=ext_words,
        extended_compounds=ext_compounds,
        extended_mwes=ext_mwes,
        bigrams_tsvs=bigrams,
        corpus_freq_tsvs=corpus_freqs,
        provenance_tag=prov_tag,
    )
    akd_verify = akd_compiler.verify_akd(ne_akd_path)
    akd_meta: Dict[str, object] = {
        "sha256": sha256_file(ne_akd_path),
        "bytes": ne_akd_path.stat().st_size,
        "gzip_bytes": akd_stats["gzip_bytes"],
        "entries": akd_stats["word_count"],
        "mwe_and_bigram_heads": akd_stats["mwe_key_count"],
        "corpus_calibrated_core": akd_stats["corpus_calibrated_core"],
        "corpus_calibrated_extended": akd_stats["corpus_calibrated_extended"],
        "format": "AKD1-v1",
        "payload_crc32": akd_verify["payload_crc32"],
        "foss_only": foss_only,
    }
    ext_meta: Dict[str, object] = {}
    if not foss_only:
        ext_meta["headword_only_vocabulary"] = {
            "upstream_repository": "https://github.com/bikashpadhikari/nepali-brihat-sabdakosh-json",
            "repository_license_scope": "MIT covers repository code only; underlying dictionary data license is unknown",
            "underlying_work": "Nepali Brihat Sabdakosh (Nepal Academy), extracted from a third-party Android app",
            "fields_extracted": ["word"],
            "definitions_or_editorial_content_included": False,
            "redistribution_permission_obtained": False,
            "owner_integration_decision": (
                "Project owner overrides: (2026-12-19) integrated normalized, deduplicated headword-only "
                "vocabulary (word field only; zero definitions or editorial content) into offline AKD1; "
                "(2026-12-22) appended normalized, deduplicated word forms appearing inside the dictionary's "
                "definition text (word forms only; zero definitions or editorial content) to improve "
                "coverage of inflected Nepali forms, transliteration, and spelling recognition."
            ),
            "files": {
                k: {
                    "path": str(ext[k].relative_to(_PIPELINE_DIR.parent.parent)),
                    "sha256": sha256_file(ext[k]),
                    "bytes": ext[k].stat().st_size,
                }
                for k in ("headwords", "definition_words", "compounds", "mwes")
                if ext[k].is_file()
            },
        }
    else:
        ext_meta["foss_only"] = True
        ext_meta["excluded_unknown_license_sources"] = [
            "extended_headwords.txt.gz",
            "extended_definition_words.txt.gz",
            "extended_compounds.txt.gz",
            "extended_mwe.txt.gz",
        ]
    ext_meta["independent_corpus_calibration"] = {
        "source": "University of Leipzig Corpora Collection (nep_news_2020_100K)",
        "url": "https://downloads.wortschatz-leipzig.de/corpora/nep_news_2020_100K.tar.gz",
        "license": "CC-BY-4.0",
        "contents": "Aggregate word frequencies and adjacent word-pair bigram weights only (zero raw sentences)",
        "files": {
            k: {
                "path": str(ext[k].relative_to(_PIPELINE_DIR.parent.parent)),
                "sha256": sha256_file(ext[k]),
                "bytes": ext[k].stat().st_size,
            }
            for k in ("leipzig_freq", "leipzig_bigrams")
            if ext[k].is_file()
        },
    }
    return akd_meta, ext_meta


def main(argv: Optional[Sequence[str]] = None) -> int:
    args = parse_args(argv)
    output_dir: Path = args.output_dir

    if args.verify_only:
        return verify_outputs(output_dir)

    if args.rebuild_akd_only:
        ne_dir = output_dir / "ne_NP"
        ne_tsv_path = ne_dir / "akshar_ne_v1.tsv"
        prov_path = ne_dir / "PROVENANCE.json"
        prov = json.loads(prov_path.read_text(encoding="utf-8"))
        akd_meta, ext_meta = compile_public_nepali_akd(
            ne_dir=ne_dir,
            ne_tsv_path=ne_tsv_path,
            foss_only=args.foss_only,
        )
        prov["generated_date_utc"] = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d")
        prov["provisional_frequencies"] = False
        prov["frequency_note"] = (
            "Independent empirical Nepali word frequencies and adjacent bigrams calibrated from "
            "University of Leipzig Corpora Collection (nep_news_2020_100K, CC-BY-4.0), preserving "
            "Akshar's conversational top tier and conservative floor for unattested rare headwords."
        )
        prov["extended_akd_sources"] = ext_meta
        prov["outputs"]["akshar_ne_v1.akd"] = akd_meta
        write_json_pretty(prov_path, prov)
        mode_tag = "pure-FOSS" if args.foss_only else "standard"
        print(
            f"[OK] Rebuilt {mode_tag} akshar_ne_v1.akd: {akd_meta['entries']:,} words, "
            f"{akd_meta['mwe_and_bigram_heads']:,} MWE/bigram heads, "
            f"raw={akd_meta['bytes']/1024:.1f} KB, gzip9={akd_meta['gzip_bytes']/1024:.1f} KB"
        )
        return verify_outputs(output_dir)

    sources = json.loads(args.sources.read_text(encoding="utf-8"))
    cache_dir: Path = args.cache_dir
    cache_dir.mkdir(parents=True, exist_ok=True)

    # Fetch and verify all pinned upstream inputs
    input_paths: Dict[str, Dict[str, Path]] = {}
    input_hashes: Dict[str, Dict[str, str]] = {}
    for locale, loc_meta in sources["locales"].items():
        input_paths[locale] = {}
        input_hashes[locale] = {}
        for key, fmeta in loc_meta["files"].items():
            dest = cache_dir / fmeta["filename"]
            digest = ensure_downloaded(
                url=fmeta["url"],
                dest=dest,
                expected_sha256=fmeta.get("sha256"),
                no_download=args.no_download,
            )
            input_paths[locale][key] = dest
            input_hashes[locale][key] = digest

    blocklist = load_blocklist(args.blocklist)
    today_utc = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d")

    # ---------------- Build Nepali (ne_NP) ----------------
    ne_dir = output_dir / "ne_NP"
    ne_dir.mkdir(parents=True, exist_ok=True)
    ne_rows, ne_stats = build_nepali_dictionary(
        dic_path=input_paths["ne_NP"]["dic"],
        aff_path=input_paths["ne_NP"]["aff"],
        max_words=args.max_nepali,
        extra_paths=args.extra_nepali,
        blocklist=blocklist,
    )
    ne_tsv_path = ne_dir / "akshar_ne_v1.tsv"
    write_tsv(
        ne_tsv_path,
        "# akshar-dict-v1 locale=ne-NP license=LGPL-2.1-data",
        ne_rows,
    )

    ne_readme_dst = ne_dir / "README_ne_NP.txt"
    ne_license_dst = ne_dir / "LICENSE_LGPL-2.1.txt"
    shutil.copyfile(input_paths["ne_NP"]["readme"], ne_readme_dst)
    shutil.copyfile(input_paths["ne_NP"]["license"], ne_license_dst)

    ne_outputs_meta: Dict[str, Dict[str, object]] = {
        "akshar_ne_v1.tsv": {
            "sha256": sha256_file(ne_tsv_path),
            "bytes": ne_tsv_path.stat().st_size,
            "entries": ne_stats["total_words"],
        },
        "README_ne_NP.txt": {
            "sha256": sha256_file(ne_readme_dst),
            "bytes": ne_readme_dst.stat().st_size,
        },
        "LICENSE_LGPL-2.1.txt": {
            "sha256": sha256_file(ne_license_dst),
            "bytes": ne_license_dst.stat().st_size,
        },
    }

    bigram_path: Optional[Path] = None
    if args.extra_bigrams:
        bigram_rows = build_nepali_bigrams(args.extra_bigrams)
        bigram_path = ne_dir / "akshar_ne_bigrams_v1.tsv"
        write_bigram_tsv(
            bigram_path,
            "# akshar-bigrams-v1 locale=ne-NP license=LGPL-2.1-data",
            bigram_rows,
        )
        ne_outputs_meta["akshar_ne_bigrams_v1.tsv"] = {
            "sha256": sha256_file(bigram_path),
            "bytes": bigram_path.stat().st_size,
            "entries": len(bigram_rows),
        }

    # Compile AKD1 v1 compact binary lexicon (pure-FOSS or standard with owner-authorized headwords)
    akd_meta, ext_meta = compile_public_nepali_akd(
        ne_dir=ne_dir,
        ne_tsv_path=ne_tsv_path,
        extra_bigram_path=bigram_path,
        foss_only=args.foss_only,
    )
    ne_outputs_meta["akshar_ne_v1.akd"] = akd_meta

    if args.extra_trigrams:
        trigram_rows = build_nepali_trigrams(args.extra_trigrams)
        trigram_path = ne_dir / "akshar_ne_trigrams_v1.tsv"
        write_trigram_tsv(
            trigram_path,
            "# akshar-trigrams-v1 locale=ne-NP license=LGPL-2.1-data",
            trigram_rows,
        )
        ne_outputs_meta["akshar_ne_trigrams_v1.tsv"] = {
            "sha256": sha256_file(trigram_path),
            "bytes": trigram_path.stat().st_size,
            "entries": len(trigram_rows),
        }

    if args.extra_romanized:
        romanized_rows = build_nepali_romanized(args.extra_romanized)
        romanized_path = ne_dir / "akshar_ne_romanized_v1.tsv"
        write_romanized_tsv(
            romanized_path,
            "# akshar-romanized-v1 locale=ne-NP license=LGPL-2.1-data",
            romanized_rows,
        )
        ne_outputs_meta["akshar_ne_romanized_v1.tsv"] = {
            "sha256": sha256_file(romanized_path),
            "bytes": romanized_path.stat().st_size,
            "entries": len(romanized_rows),
        }

    ne_src = sources["locales"]["ne_NP"]
    ne_provenance = {
        "schema_version": "1.0",
        "locale": "ne-NP",
        "dictionary_version": "akshar_ne_v1",
        "generated_date_utc": today_utc,
        "generator": "tools/dict-pipeline/build_dictionaries.py",
        "license": ne_src["license"],
        "license_spdx": ne_src["license_spdx"],
        "license_boundary": ne_src["license_boundary"],
        "attribution": ne_src["attribution"],
        "provisional_frequencies": False,
        "frequency_note": (
            "Independent empirical Nepali word frequencies and adjacent bigrams calibrated from "
            "University of Leipzig Corpora Collection (nep_news_2020_100K, CC-BY-4.0), preserving "
            "Akshar's conversational top tier and conservative floor for unattested rare headwords."
        ),
        "extended_akd_sources": ext_meta,
        "living_essentials_note": (
            "Includes a small audited set of Akshar-contributed living Nepal Academy standard "
            "forms (e.g. तपाईं, र, लाई, मलाई, गर्नुहोस्, खान्छ, पिउनु) and secondary living variants "
            "(flags bit 1 / value 2) dedicated compatibly into this LGPL-2.1 data pack."
        ),
        "flags_bitmask": {
            "1": "OFFENSIVE_OR_NOSUGGEST (suppress unsolicited suggestions; never censors explicit typing)",
            "2": "LIVING_VARIANT (secondary living orthographic variant)",
            "4": "EXTENDED_VOCABULARY (unranked extended headword in AKD1 binary lexicon)",
            "8": "COMPOUND (hyphenated Devanagari compound in AKD1 binary lexicon)",
        },
        "sources": {
            key: {
                "filename": fmeta["filename"],
                "url": fmeta["url"],
                "sha256": input_hashes["ne_NP"][key],
            }
            for key, fmeta in ne_src["files"].items()
        },
        "extra_inputs": [str(p) for p in args.extra_nepali],
        "counts": ne_stats,
        "outputs": ne_outputs_meta,
    }
    if args.extra_bigrams:
        ne_provenance["extra_bigrams_inputs"] = [str(p) for p in args.extra_bigrams]
    if args.extra_trigrams:
        ne_provenance["extra_trigrams_inputs"] = [str(p) for p in args.extra_trigrams]
    if args.extra_romanized:
        ne_provenance["extra_romanized_inputs"] = [str(p) for p in args.extra_romanized]
    write_json_pretty(ne_dir / "PROVENANCE.json", ne_provenance)

    # ---------------- Build English (en_US) ----------------
    en_dir = output_dir / "en_US"
    en_dir.mkdir(parents=True, exist_ok=True)
    en_rows, data_json_map, en_stats = build_english_dictionary(
        dic_path=input_paths["en_US"]["dic"],
        aff_path=input_paths["en_US"]["aff"],
        max_words=args.max_english,
        blocklist=blocklist,
    )
    en_tsv_path = en_dir / "akshar_en_v1.tsv"
    write_tsv(
        en_tsv_path,
        "# akshar-dict-v1 locale=en-US license=SCOWL-Permissive",
        en_rows,
    )

    data_json_path = output_dir / "data.json"
    write_data_json_compact(data_json_path, data_json_map)

    en_readme_dst = en_dir / "README_en_US.txt"
    shutil.copyfile(input_paths["en_US"]["readme"], en_readme_dst)

    en_src = sources["locales"]["en_US"]
    en_provenance = {
        "schema_version": "1.0",
        "locale": "en-US",
        "dictionary_version": "akshar_en_v1",
        "generated_date_utc": today_utc,
        "generator": "tools/dict-pipeline/build_dictionaries.py",
        "license": en_src["license"],
        "license_spdx": en_src["license_spdx"],
        "license_boundary": en_src["license_boundary"],
        "attribution": en_src["attribution"],
        "provisional_frequencies": True,
        "frequency_note": (
            "Quantized 1..255 tiered frequency weighting boosting top everyday English words "
            "strictly within the SCOWL size-60 vocabulary (100% of emitted words originate from "
            "SCOWL en_US.dic + en_US.aff)."
        ),
        "flags_bitmask": {
            "1": "OFFENSIVE_OR_NOSUGGEST (derived from SCOWL '!' NOSUGGEST flag and optional --blocklist)",
        },
        "sources": {
            key: {
                "filename": fmeta["filename"],
                "url": fmeta["url"],
                "sha256": input_hashes["en_US"][key],
            }
            for key, fmeta in en_src["files"].items()
        },
        "counts": en_stats,
        "outputs": {
            "akshar_en_v1.tsv": {
                "sha256": sha256_file(en_tsv_path),
                "bytes": en_tsv_path.stat().st_size,
                "entries": en_stats["total_words"],
            },
            "../data.json": {
                "sha256": sha256_file(data_json_path),
                "bytes": data_json_path.stat().st_size,
                "entries": en_stats["data_json_words"],
            },
            "README_en_US.txt": {
                "sha256": sha256_file(en_readme_dst),
                "bytes": en_readme_dst.stat().st_size,
            },
        },
    }
    write_json_pretty(en_dir / "PROVENANCE.json", en_provenance)

    print(
        f"[OK] Built ne_NP ({ne_stats['total_words']} words: "
        f"{ne_stats['unique_valid_roots']} MPP roots + {ne_stats['affix_expanded_words']} SFX expanded + "
        f"{ne_stats['living_essentials_added']} living essentials + {ne_stats['extra_nepali_added']} extra)"
    )
    print(
        f"[OK] Built en_US ({en_stats['total_words']} TSV words, {en_stats['data_json_words']} data.json words: "
        f"{en_stats['unique_valid_roots']} SCOWL roots + {en_stats['affix_expanded_words']} affix expanded)"
    )

    return verify_outputs(output_dir)


if __name__ == "__main__":
    raise SystemExit(main())
