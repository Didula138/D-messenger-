const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const { describe, it, before, after, beforeEach } = require("node:test");
const { readFileSync } = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const RULES_PATH = "./firestore.rules";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

describe("D messenger Firestore Security Rules", () => {
  before(async () => {
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        rules: readFileSync(RULES_PATH, "utf8"),
        host: emulatorHost,
        port: emulatorPort,
      },
    });
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  beforeEach(async () => {
    if (testEnv) {
      await testEnv.clearFirestore();
    }
  });

  it("denies unauthenticated reads and writes on private collections", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(anonDb.collection("users").doc("alice").get());
    await assertFails(anonDb.collection("public_profiles").doc("alice").get());
    await assertFails(anonDb.collection("chats").doc("alice_bob").get());
    await assertFails(anonDb.collection("statuses").doc("s1").get());
    await assertFails(anonDb.collection("calls").doc("c1").get());
    await assertFails(anonDb.collection("communities").doc("comm_1").get());
    await assertFails(
      anonDb.collection("users").doc("alice").set({ uid: "alice", name: "Alice" })
    );
  });

  it("enforces owner-only access on /users, /accounts, /user_settings and blocks password field", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();

    await assertSucceeds(
      aliceDb.collection("users").doc("alice").set({
        uid: "alice",
        name: "Alice",
        email: "alice@example.com",
        username: "alice",
        isOnline: true,
        lastSeen: 1000,
      })
    );

    await assertSucceeds(aliceDb.collection("users").doc("alice").get());
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").update({ chatTheme: "midnight" })
    );

    await assertFails(
      aliceDb.collection("users").doc("alice").set({
        uid: "alice",
        name: "Alice",
        password: "secret",
      })
    );

    await assertFails(bobDb.collection("users").doc("alice").get());
    await assertFails(
      bobDb.collection("users").doc("alice").update({ name: "Hacked" })
    );
    await assertFails(aliceDb.collection("users").get());

    await assertSucceeds(
      aliceDb
        .collection("users")
        .doc("alice")
        .collection("accounts")
        .doc("sec_1")
        .set({
          uid: "sec_1",
          name: "Work Alice",
          ownerUid: "alice",
          accountType: "SECONDARY_ACCOUNT",
        })
    );
    await assertFails(
      bobDb.collection("users").doc("alice").collection("accounts").get()
    );
    await assertSucceeds(
      aliceDb.collection("user_settings").doc("alice").set({ chatTheme: "amoled" })
    );
    await assertFails(bobDb.collection("user_settings").doc("alice").get());
  });

  it("allows authenticated O(1) lookup on /public_profiles and /usernames without PII", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();

    await assertSucceeds(
      aliceDb.collection("public_profiles").doc("alice").set({
        uid: "alice",
        name: "Alice",
        username: "alice",
        usernameLower: "alice",
        isOnline: true,
        lastSeen: 1000,
      })
    );
    await assertSucceeds(
      aliceDb.collection("usernames").doc("alice").set({
        uid: "alice",
        name: "Alice",
        username: "alice",
        usernameLower: "alice",
      })
    );

    await assertFails(
      aliceDb.collection("public_profiles").doc("alice").set({
        uid: "alice",
        name: "Alice",
        email: "alice@example.com",
      })
    );

    await assertSucceeds(bobDb.collection("public_profiles").doc("alice").get());
    await assertSucceeds(bobDb.collection("usernames").doc("alice").get());
    await assertFails(bobDb.collection("usernames").get());
    await assertFails(
      bobDb.collection("public_profiles").doc("alice").update({ name: "Bob" })
    );
  });

  it("scopes chats, batched messages, reactions/read receipts, and collectionGroup purge to members only", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const eveDb = testEnv.authenticatedContext("eve").firestore();

    const chatId = "alice_bob";
    const msgId = "msg_1";

    const batch = aliceDb.batch();
    batch.set(aliceDb.collection("chats").doc(chatId), {
      chatId,
      members: ["alice", "bob"],
      lastMessage: "Hello Bob",
      lastMessageTime: 2000,
      isGroup: false,
      unreadCounts: { alice: 0, bob: 1 },
    });
    batch.set(
      aliceDb.collection("chats").doc(chatId).collection("messages").doc(msgId),
      {
        messageId: msgId,
        chatId,
        senderId: "alice",
        senderName: "Alice",
        memberUids: ["alice", "bob"],
        text: "Hello Bob",
        timestamp: 2000,
        status: "SENT",
        mediaType: "text",
        expiresAt: 1000,
        reactions: {},
      }
    );
    batch.set(aliceDb.collection("fcm_notifications").doc(msgId), {
      notificationId: msgId,
      recipientId: "bob",
      senderId: "alice",
      senderName: "Alice",
      text: "Hello Bob",
      chatId,
      timestamp: 2000,
    });
    await assertSucceeds(batch.commit());

    await assertSucceeds(
      bobDb
        .collection("chats")
        .where("members", "array-contains", "bob")
        .orderBy("lastMessageTime", "desc")
        .limit(30)
        .get()
    );
    await assertSucceeds(
      bobDb
        .collection("chats")
        .doc(chatId)
        .collection("messages")
        .where("memberUids", "array-contains", "bob")
        .orderBy("timestamp", "desc")
        .limit(50)
        .get()
    );
    await assertSucceeds(
      bobDb
        .collection("chats")
        .doc(chatId)
        .collection("messages")
        .doc(msgId)
        .update({
          status: "READ",
          reactions: { bob: "👍" },
        })
    );

    await assertFails(eveDb.collection("chats").doc(chatId).get());
    await assertFails(
      eveDb
        .collection("chats")
        .doc(chatId)
        .collection("messages")
        .doc(msgId)
        .get()
    );
    await assertFails(
      eveDb
        .collection("chats")
        .doc(chatId)
        .collection("messages")
        .doc("msg_eve")
        .set({
          messageId: "msg_eve",
          chatId,
          senderId: "eve",
          memberUids: ["alice", "bob", "eve"],
          text: "Intrusion",
          timestamp: 3000,
        })
    );

    await assertSucceeds(
      aliceDb
        .collectionGroup("messages")
        .where("memberUids", "array-contains", "alice")
        .where("expiresAt", ">", 0)
        .where("expiresAt", "<=", 5000)
        .limit(100)
        .get()
    );
    await assertFails(
      eveDb.collectionGroup("messages").where("expiresAt", ">", 0).get()
    );
  });

  it("enforces visibleTo scoping on statuses and participant-only rules on calls + audio_stream", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const eveDb = testEnv.authenticatedContext("eve").firestore();

    await assertSucceeds(
      aliceDb.collection("statuses").doc("st_1").set({
        statusId: "st_1",
        userId: "alice",
        userName: "Alice",
        text: "Good morning",
        timestamp: 5000,
        visibleTo: ["alice", "bob"],
      })
    );

    await assertSucceeds(
      bobDb
        .collection("statuses")
        .where("visibleTo", "array-contains", "bob")
        .where("timestamp", ">=", 1000)
        .orderBy("timestamp", "desc")
        .limit(50)
        .get()
    );
    await assertFails(eveDb.collection("statuses").doc("st_1").get());
    await assertFails(bobDb.collection("statuses").doc("st_1").delete());

    await assertSucceeds(
      aliceDb.collection("calls").doc("call_1").set({
        callId: "call_1",
        callerId: "alice",
        receiverId: "bob",
        status: "ringing",
        timestamp: 6000,
      })
    );
    await assertSucceeds(
      bobDb.collection("calls").doc("call_1").update({ status: "connected" })
    );
    await assertFails(eveDb.collection("calls").doc("call_1").get());

    await assertSucceeds(
      aliceDb
        .collection("calls")
        .doc("call_1")
        .collection("audio_stream")
        .doc("alice")
        .set({
          senderId: "alice",
          seq: 1,
          data: "YWJj",
          volume: 0.5,
          timestamp: 6100,
        })
    );
    await assertSucceeds(
      bobDb
        .collection("calls")
        .doc("call_1")
        .collection("audio_stream")
        .doc("alice")
        .get()
    );
    await assertFails(
      eveDb
        .collection("calls")
        .doc("call_1")
        .collection("audio_stream")
        .doc("alice")
        .get()
    );
    await assertFails(
      bobDb
        .collection("calls")
        .doc("call_1")
        .collection("audio_stream")
        .doc("alice")
        .set({
          senderId: "bob",
          seq: 2,
          data: "YWJj",
          timestamp: 6200,
        })
    );
  });

  it("allows single-doc get on version_control/update and denies listing or client writes", async () => {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await ctx.firestore().collection("version_control").doc("update").set({
        latestVersion: "2.0.0",
        versionCode: 2,
      });
    });

    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    await assertSucceeds(
      aliceDb.collection("version_control").doc("update").get()
    );
    await assertFails(aliceDb.collection("releases").get());
    await assertFails(
      aliceDb
        .collection("version_control")
        .doc("update")
        .set({ latestVersion: "9.9.9" })
    );
  });

  it("enforces unreadCounts updates, author-only message edits, and owner-only starred_messages", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const eveDb = testEnv.authenticatedContext("eve").firestore();

    const chatId = "alice_bob";
    const msgId = "msg_edit_1";

    await assertSucceeds(
      aliceDb.collection("chats").doc(chatId).set({
        chatId,
        members: ["alice", "bob"],
        lastMessage: "Original text",
        lastMessageTime: 2000,
        isGroup: false,
        unreadCounts: { alice: 0, bob: 1 },
      })
    );
    await assertSucceeds(
      aliceDb
        .collection("chats")
        .doc(chatId)
        .collection("messages")
        .doc(msgId)
        .set({
          messageId: msgId,
          chatId,
          senderId: "alice",
          senderName: "Alice",
          memberUids: ["alice", "bob"],
          text: "Original text",
          timestamp: 2000,
          status: "SENT",
          mediaType: "text",
          isEdited: false,
          editedAt: 0,
          reactions: {},
        })
    );

    // Bob can reset his own unreadCounts entry
    await assertSucceeds(
      bobDb.collection("chats").doc(chatId).update({
        "unreadCounts.bob": 0,
      })
    );

    // Author (Alice) can edit her own message text
    await assertSucceeds(
      aliceDb
        .collection("chats")
        .doc(chatId)
        .collection("messages")
        .doc(msgId)
        .update({
          text: "Edited text",
          isEdited: true,
          editedAt: 2500,
        })
    );

    // Recipient (Bob) cannot edit Alice's message text
    await assertFails(
      bobDb
        .collection("chats")
        .doc(chatId)
        .collection("messages")
        .doc(msgId)
        .update({
          text: "Tampered by Bob",
          isEdited: true,
          editedAt: 2600,
        })
    );

    // Owner-only starred_messages CRUD
    await assertSucceeds(
      bobDb
        .collection("users")
        .doc("bob")
        .collection("starred_messages")
        .doc(msgId)
        .set({
          messageId: msgId,
          chatId,
          chatName: "Alice",
          senderId: "alice",
          senderName: "Alice",
          text: "Edited text",
          mediaType: "text",
          timestamp: 2000,
          starredAt: 2700,
        })
    );
    await assertSucceeds(
      bobDb.collection("users").doc("bob").collection("starred_messages").get()
    );
    await assertFails(
      eveDb.collection("users").doc("bob").collection("starred_messages").get()
    );
    await assertFails(
      eveDb
        .collection("users")
        .doc("bob")
        .collection("starred_messages")
        .doc("hack")
        .set({
          messageId: "hack",
          chatId,
          timestamp: 1000,
          starredAt: 1000,
        })
    );
    await assertSucceeds(
      bobDb
        .collection("users")
        .doc("bob")
        .collection("starred_messages")
        .doc(msgId)
        .delete()
    );
  });

  it("enforces member-scoped reads, admin updates, and self-leave on /communities", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const eveDb = testEnv.authenticatedContext("eve").firestore();

    const communityId = "comm_1";

    await assertSucceeds(
      aliceDb.collection("communities").doc(communityId).set({
        communityId,
        name: "Engineering Hub",
        description: "Updates and topic chats",
        creatorId: "alice",
        adminUids: ["alice"],
        memberUids: ["alice", "bob"],
        announcementChatId: "group_ann_1",
        linkedChatIds: ["grp_1"],
        createdAt: 4000,
      })
    );

    // Member list query & get succeed for Alice & Bob; Eve is denied
    await assertSucceeds(
      bobDb
        .collection("communities")
        .where("memberUids", "array-contains", "bob")
        .orderBy("createdAt", "desc")
        .limit(30)
        .get()
    );
    await assertFails(eveDb.collection("communities").doc(communityId).get());

    // Admin (Alice) can link new group chats and rename community
    await assertSucceeds(
      aliceDb.collection("communities").doc(communityId).update({
        name: "Engineering Hub v2",
        linkedChatIds: ["grp_1", "grp_2"],
      })
    );

    // Non-admin member (Bob) cannot rename or modify linkedChatIds
    await assertFails(
      bobDb.collection("communities").doc(communityId).update({
        name: "Hijacked",
      })
    );

    // Non-admin member (Bob) CAN remove himself from memberUids (leave community)
    await assertSucceeds(
      bobDb.collection("communities").doc(communityId).update({
        memberUids: ["alice"],
      })
    );

    // Bob cannot delete Alice's community; Alice (creator) can delete it
    await assertFails(bobDb.collection("communities").doc(communityId).delete());
    await assertSucceeds(
      aliceDb.collection("communities").doc(communityId).delete()
    );
  });

  it("enforces per-voter poll voting, chat pinning, and owner-only block/mute/theme preferences", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const eveDb = testEnv.authenticatedContext("eve").firestore();

    const chatId = "alice_bob";
    const pollMsgId = "poll_1";

    await assertSucceeds(
      aliceDb.collection("chats").doc(chatId).set({
        chatId,
        members: ["alice", "bob"],
        lastMessage: "Poll: Lunch spot?",
        lastMessageTime: 5000,
        isGroup: false,
      })
    );

    await assertSucceeds(
      aliceDb
        .collection("chats")
        .doc(chatId)
        .collection("messages")
        .doc(pollMsgId)
        .set({
          messageId: pollMsgId,
          chatId,
          senderId: "alice",
          senderName: "Alice",
          memberUids: ["alice", "bob"],
          text: "Poll: Lunch spot?",
          timestamp: 5000,
          status: "SENT",
          mediaType: "poll",
          pollQuestion: "Lunch spot?",
          pollOptionsJson: '["Ramen","Tacos","Sushi"]',
          pollAllowMultiple: false,
          pollVotes: { alice: "0" },
        })
    );

    // Bob can vote under his own UID key
    await assertSucceeds(
      bobDb
        .collection("chats")
        .doc(chatId)
        .collection("messages")
        .doc(pollMsgId)
        .update({
          "pollVotes.bob": "2",
        })
    );

    // Bob cannot overwrite Alice's vote key
    await assertFails(
      bobDb
        .collection("chats")
        .doc(chatId)
        .collection("messages")
        .doc(pollMsgId)
        .update({
          "pollVotes.alice": "1",
        })
    );

    // Chat members can pin/unpin messages; non-members cannot
    await assertSucceeds(
      bobDb.collection("chats").doc(chatId).update({
        pinnedMessageId: pollMsgId,
        pinnedMessageText: "Poll: Lunch spot?",
        pinnedMessageSender: "Alice",
      })
    );
    await assertFails(
      eveDb.collection("chats").doc(chatId).update({
        pinnedMessageId: "hack",
      })
    );

    // Owner-only user_settings preferences (block, mute, pin, theme, accent)
    await assertSucceeds(
      aliceDb.collection("user_settings").doc("alice").set({
        chatTheme: "midnight_blue",
        bubbleAccent: "sapphire",
        blockedUserIds: ["eve"],
        mutedChatIds: [chatId],
        pinnedChatIds: [chatId],
      })
    );
    await assertFails(bobDb.collection("user_settings").doc("alice").get());
    await assertFails(
      bobDb.collection("user_settings").doc("alice").update({
        blockedUserIds: [],
      })
    );
  });
});
