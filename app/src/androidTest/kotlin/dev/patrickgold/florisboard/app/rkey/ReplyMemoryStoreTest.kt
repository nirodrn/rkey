/*
 * Copyright (C) 2026 The Rkey Contributors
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

package dev.patrickgold.florisboard.app.rkey

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReplyMemoryStoreTest {
    @Test
    fun savesSearchesDeduplicatesAndClearsLocally() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "rkey_reply_memory_test_${UUID.randomUUID()}.db"
        val store = ReplyMemoryStore(context, databaseName)
        val savedReply = "Let's meet for lunch on Friday."
        try {
            store.save(savedReply)
            store.save(savedReply)

            assertEquals(listOf(savedReply), store.search("lunch Friday"))

            store.clear()
            assertTrue(store.search("lunch").isEmpty())
        } finally {
            store.close()
            context.deleteDatabase(databaseName)
        }
    }
}
