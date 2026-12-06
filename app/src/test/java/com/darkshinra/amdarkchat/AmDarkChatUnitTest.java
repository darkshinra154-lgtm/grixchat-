package com.darkshinra.amdarkchat;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.darkshinra.amdarkchat.data.local.LocalCacheDbHelper;
import com.darkshinra.amdarkchat.data.models.Message;
import com.darkshinra.amdarkchat.security.AppLockManager;
import com.darkshinra.amdarkchat.security.PkceUtils;
import com.darkshinra.amdarkchat.utils.ValidationUtils;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {34})
public class AmDarkChatUnitTest {

    @Test
    public void validationRulesWork() {
        Assert.assertTrue(ValidationUtils.isValidEmail("user@example.com"));
        Assert.assertFalse(ValidationUtils.isValidEmail("bad-email"));
        Assert.assertTrue(ValidationUtils.isValidUsername("ahmed_99"));
        Assert.assertFalse(ValidationUtils.isValidUsername("ab"));
        Assert.assertFalse(ValidationUtils.isValidUsername("Bad User!"));
        Assert.assertTrue(ValidationUtils.isStrongPassword("Pass1234"));
        Assert.assertFalse(ValidationUtils.isStrongPassword("1234567"));
        Assert.assertEquals("https://supabase.com", ValidationUtils.extractFirstUrl("check supabase.com now"));
    }

    @Test
    public void pkceGeneratesVerifierAndChallenge() {
        String verifier = PkceUtils.generateCodeVerifier();
        String challenge = PkceUtils.generateCodeChallenge(verifier);
        Assert.assertNotNull(verifier);
        Assert.assertNotNull(challenge);
        Assert.assertNotEquals(verifier, challenge);
        Assert.assertTrue(challenge.length() >= 32);
    }

    @Test
    public void sqliteOutboxIsIdempotentAndDraftsPersist() {
        Context ctx = ApplicationProvider.getApplicationContext();
        LocalCacheDbHelper db = LocalCacheDbHelper.getInstance(ctx);
        db.clearAllForLogout();

        Message m = new Message();
        m.clientMsgId = "client-uuid-1";
        m.conversationId = "conv-1";
        m.senderId = "user-1";
        m.messageType = "text";
        m.body = "مرحباً";
        m.createdAt = "2026-12-06T20:00:00Z";

        db.enqueueOutbox(m);
        db.enqueueOutbox(m); // duplicate clientMsgId must be ignored
        List<Message> pending = db.getPendingOutbox("conv-1");
        Assert.assertEquals(1, pending.size());

        db.saveDraft("conv-1", "مسودة رسالة");
        Assert.assertEquals("مسودة رسالة", db.getDraft("conv-1"));
        db.removeFromOutbox("client-uuid-1");
        Assert.assertEquals(0, db.getPendingOutbox("conv-1").size());
    }

    @Test
    public void appLockPinHashesAndVerifies() {
        Context ctx = ApplicationProvider.getApplicationContext();
        AppLockManager lock = AppLockManager.getInstance(ctx);
        lock.setPin("2580");
        Assert.assertTrue(lock.verifyPin("2580"));
        Assert.assertFalse(lock.verifyPin("0000"));
    }
}
