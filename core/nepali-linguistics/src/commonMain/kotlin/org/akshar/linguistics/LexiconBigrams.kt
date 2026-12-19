/*
 * Copyright (C) 2026 The Akshar Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.akshar.linguistics

/** Common Nepali word bigrams (`previous next weight`, weight 1..100) for context and prediction. */
internal object LexiconBigrams {

    const val BIGRAMS: String = """
मेरो नाम 100
मेरो देश 85
मेरो घर 85
मेरो साथी 70
मेरो परिवार 60
मेरो काम 50
मेरी आमा 70
मेरो बुवा 60
तपाईंको नाम 100
तपाईंको घर 70
तपाईंलाई कस्तो 70
तपाईं कस्तो 70
तपाईं कहाँ 60
तिम्रो नाम 90
तिम्रो घर 60
हाम्रो देश 90
हाम्रो घर 60
हाम्रो परिवार 50
हाम्रो संस्कृति 40
नाम के 70
के छ 100
के हो 80
के भयो 80
के गर्दै 70
के गर्ने 60
कस्तो छ 100
कस्तो हुनुहुन्छ 60
सन्चै छ 90
सन्चै हुनुहुन्छ 80
ठीक छ 100
ठिक छ 80
राम्रो छ 90
राम्रो भयो 60
म घर 70
म जान्छु 80
म खान्छु 60
म गर्छु 70
म आउँछु 60
म पनि 60
म त 50
म नेपाली 40
घर जान्छु 100
घर गएँ 60
घर आउनुहोस् 50
भात खान्छु 90
भात खाएँ 70
भात खानुभयो 60
खाना खान्छु 80
खाना खानुभयो 90
खाना खायो 60
पानी पिउँछु 70
पानी पर्~यो 70
पानी पर्छ 60
स्कुल जान्छु 70
कलेज जान्छु 60
अफिस जान्छु 60
बजार जान्छु 60
काठमाडौं जान्छु 50
नमस्ते हजुर 60
धेरै धन्यवाद 100
धेरै राम्रो 80
धेरै माया 60
फेरि भेटौंला 80
भोलि भेटौंला 60
नेपाल सरकार 80
नेपाली भाषा 70
नेपाली साहित्य 60
नेपाली जनता 50
काम गर्छु 80
काम गर्दै 60
काम गर्नुपर्छ 60
काम छ 50
काम भयो 50
कुरा गर्नुहोस् 50
कुरा भयो 50
माफ गर्नुहोस् 100
थाहा छ 80
थाहा छैन 90
मलाई थाहा 80
मलाई लाग्छ 70
मलाई मन 60
मलाई भोक 50
कहाँ जाने 60
कहाँ हो 50
कहाँ हुनुहुन्छ 50
कति हो 60
कति बज्यो 60
अलि ढिला 60
ढिला हुन्छ 60
ढिला भयो 60
हार्दिक शुभकामना 70
जन्मदिनको शुभकामना 70
नयाँ वर्ष 60
सहयोग गर्नुहोस् 50
जानकारी दिनुहोस् 50
ध्यान दिनुहोस् 50
गर्न सक्छु 60
गर्न सक्छ 50
जान सक्छु 40
प्रदेश सरकार 50
स्थानीय तह 40
शिक्षा मन्त्रालय 40
विकास निर्माण 40
आज म 40
आज के 40
यो के 50
यो हो 50
त्यो हो 40
हजुर सन्चै 50
धन्यवाद हजुर 40
"""
}
