import { readFileSync } from "node:fs";
import test from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import { doc, getDoc, setDoc, updateDoc, deleteDoc, collection, getDocs, serverTimestamp } from "firebase/firestore";

const DB_ID = "ai-studio-android-dystopia-0cad83d4-fad2-40c0-82f1-809851544f45";
const rules = readFileSync("firestore.rules", "utf8");

function validEventPayload() {
  return {
    title: "Festival Test",
    subtitle: "Lyon",
    rulesNote: "",
    themeKey: "navy_blue",
    scheduleMode: "daytime",
    days: [
      {
        id: "day-1",
        title: "Samedi 12 décembre",
        shortLabel: "Sam 12 déc",
        year: 2026,
        month: 12,
        dayOfMonth: 12,
        scheduleMode: "daytime",
        stages: [{ id: "stg-1", name: "Scène A", color: "leaf" }],
        slots: [
          {
            id: "sl-1",
            stageId: "stg-1",
            stageName: "Scène A",
            startMin: 600,
            endMin: 660,
            name: "Ouverture",
            sub: "Keynote",
            stageColor: "leaf",
          },
        ],
      },
    ],
  };
}

test("Firestore rules enforce ownership, schema validation, and anti-enumeration", async (t) => {
  const testEnv = await initializeTestEnvironment({
    projectId: "demo-timetable-live",
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules,
    },
  });

  t.after(async () => {
    await testEnv.cleanup();
  });

  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
  const anonDb = testEnv.unauthenticatedContext().firestore(DB_ID);

  // Unauthenticated access denied
  await assertFails(getDoc(doc(anonDb, "users/alice/events/evt-1")));
  await assertFails(getDoc(doc(anonDb, "shared_timetables/ABC123")));

  // Owner can create & read user event
  const aliceEvtRef = doc(aliceDb, "users/alice/events/evt-1");
  await assertSucceeds(
    setDoc(aliceEvtRef, {
      userId: "alice",
      ...validEventPayload(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(getDoc(aliceEvtRef));

  // Bob cannot read or write Alice's event
  await assertFails(getDoc(doc(bobDb, "users/alice/events/evt-1")));
  await assertFails(
    setDoc(doc(bobDb, "users/alice/events/evt-2"), {
      userId: "alice",
      ...validEventPayload(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Invalid themeKey or extra unexpected field denied
  await assertFails(
    setDoc(doc(aliceDb, "users/alice/events/evt-bad"), {
      userId: "alice",
      ...validEventPayload(),
      themeKey: "teal_bad",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Preferences state validation
  const alicePrefsRef = doc(aliceDb, "users/alice/preferences/state");
  await assertSucceeds(
    setDoc(alicePrefsRef, {
      userId: "alice",
      activeEventId: "evt-1",
      favIds: ["sl-1"],
      alertsEnabled: true,
      scope: "fav",
      leadMinutes: 10,
      useLocalTimezone: true,
      keepScreenOn: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(bobDb, "users/alice/preferences/state")));

  // Shared timetable: signed-in user can get by code, cannot list collection, only owner mutates
  const shareRef = doc(aliceDb, "shared_timetables/FEST26");
  await assertSucceeds(
    setDoc(shareRef, {
      ownerId: "alice",
      ownerName: "Alice",
      event: validEventPayload(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(getDoc(doc(bobDb, "shared_timetables/FEST26")));
  await assertFails(getDocs(collection(bobDb, "shared_timetables")));
  await assertFails(deleteDoc(doc(bobDb, "shared_timetables/FEST26")));
  await assertSucceeds(deleteDoc(shareRef));
});
