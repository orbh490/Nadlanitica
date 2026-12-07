# העלאת נדלניטיקה לאוויר – בחינם, בלי דומיין

המטרה: אתר חי בכתובת חינמית (למשל `https://nadlanitica.onrender.com`), בלי כרטיס אשראי ובלי מנויים.

| חלק | שירות | עלות |
|---|---|---|
| השרת | Render, מסלול חינמי | 0 |
| מסד הנתונים | Neon (כבר פתוח ונבדק) | 0 |
| שליחת מיילים | הג'ימייל של הפרויקט | 0 |
| הצפנה (https) | אוטומטית עם הכתובת של Render | 0 |

> ⚠️ **סיסמאות ומפתחות מזינים רק במסך ההגדרות של Render** – אף פעם לא בקובץ בפרויקט, לא בגיט ולא בצ'אט.

---

## שלב 1: חיבור הג'ימייל של הפרויקט (Gmail API)

האתר שולח מיילי אימות, איפוס סיסמה והתראות מהתיבה `nadlanitica@gmail.com`. השרת החינמי של Render **חוסם שליחת מייל רגילה (SMTP)**, ולכן סיסמת אפליקציה לא עובדת שם. במקום זה האתר שולח דרך Gmail API, וצריך לתת לו הרשאה לשלוח בלבד (בלי גישה לקריאת הדואר). זו הגדרה חד-פעמית של כ-15 דקות, כולה בחשבון `nadlanitica@gmail.com`.

**א. פרויקט ב-Google Cloud (חינמי, בלי כרטיס):**
1. נכנסים ל-`https://console.cloud.google.com`, מחוברים כ-`nadlanitica@gmail.com`.
2. למעלה בבחירת הפרויקט: **New project**, נותנים שם `nadlanitica` ולוחצים **Create**. מוודאים שהפרויקט החדש נבחר.
3. בחיפוש למעלה כותבים **Gmail API**, נכנסים ולוחצים **Enable**.

**ב. מסך ההסכמה:**
1. בחיפוש: **Google Auth Platform** (או **OAuth consent screen**), ואז **Get started**.
2. **App name:** `נדלניטיקה`, **User support email:** `nadlanitica@gmail.com`, ממשיכים.
3. **Audience:** בוחרים **External**. ממשיכים, ממלאים מייל ליצירת קשר, מאשרים ו-**Create**.
4. בתפריט **Audience** לוחצים **Publish app** ומאשרים, כך שהמצב יהיה **In production**. **חשוב:** במצב Testing ההרשאה פגה אחרי 7 ימים והמיילים יפסיקו. אין צורך באימות של גוגל, כי רק אתה משתמש בזה.

**ג. מפתח לאפליקציה:**
1. בתפריט **Clients**: **Create client**, וב-**Application type** בוחרים **Web application**.
2. תחת **Authorized redirect URIs** מוסיפים בדיוק: `https://developers.google.com/oauthplayground`
3. **Create**. מעתיקים את **Client ID** ואת **Client secret**.

**ד. הרשאת שליחה (refresh token):**
1. נכנסים ל-`https://developers.google.com/oauthplayground`.
2. גלגל השיניים מימין למעלה: מסמנים **Use your own OAuth credentials** ומדביקים את ה-Client ID וה-Client secret.
3. משמאל, בתיבה **Input your own scopes**, כותבים: `https://www.googleapis.com/auth/gmail.send` ולוחצים **Authorize APIs**.
4. בוחרים את החשבון `nadlanitica@gmail.com`. מופיעה אזהרה "Google hasn't verified this app": לוחצים **Advanced**, אחר כך **Go to נדלניטיקה (unsafe)**, ואז **Continue / Allow**. זו האפליקציה שלך, אז זה בסדר.
5. חוזרים ל-Playground ולוחצים **Exchange authorization code for tokens**. מעתיקים את **Refresh token**.

שלושת הערכים (Client ID, Client secret, Refresh token) נכנסים ל-Render בשלב 4. לא שומרים אותם בשום קובץ.

## שלב 2: מפתח ניהול

המפתח שמגן על עמוד הלידים (`/leads.html`). ליצור מחרוזת אקראית ארוכה – למשל בפקודה הזו ב-PowerShell:

```powershell
[guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
```

לשמור את התוצאה במקום בטוח (למשל מנהל סיסמאות). זה הערך של `ADMIN_KEY`.

## שלב 3: פתיחת השירות ב-Render

1. להיכנס ל-`https://render.com` ולהירשם **עם חשבון הגיטהאב** (Sign in with GitHub). לפי מה שידוע לי, המסלול החינמי לא דורש כרטיס אשראי – אם בכל זאת מבקשים, לעצור ולבדוק.
2. **New ← Web Service**, ולחבר את המאגר `orbh490/Nadlanitica` (לאשר ל-Render גישה למאגר הזה בלבד).
3. למלא:
   - **Name:** `nadlanitica` – זה קובע את הכתובת. אם השם תפוס, Render יוסיף לו תוספת, וזו תהיה הכתובת.
   - **Branch:** הענף העדכני ביותר – כרגע `feat/free-deploy` (אחרי שנמזג הכל ל-`main`, להחליף ל-`main`).
   - **Region:** Frankfurt (הכי קרוב לישראל, ובאותו אזור כמו מסד הנתונים ב-Neon).
   - **Language / Runtime:** Docker.
   - **Instance Type:** Free.
4. תחת **Environment Variables** להוסיף את כל המשתנים מהטבלה בשלב 4.
5. **Create Web Service**. הבנייה הראשונה לוקחת כ-5–10 דקות.

## שלב 4: משתני הסביבה

| משתנה | ערך |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `production` |
| `PG_HOST` | הכתובת מ-Neon (מתחילה ב-`ep-` ומסתיימת ב-`neon.tech`) |
| `PG_DATABASE` | `nadlanitica` |
| `PG_USER` | `nadlanitica_owner` |
| `PG_PASSWORD` | הסיסמה מ-Neon |
| `PG_APP_USER` | `nadlanitica_app` – המשתמש המוגבל משלב 7 (בלי זה האתר עובד עם הבעלים) |
| `PG_APP_PASSWORD` | הסיסמה של המשתמש המוגבל משלב 7 |
| `GMAIL_CLIENT_ID` | ה-Client ID משלב 1ג |
| `GMAIL_CLIENT_SECRET` | ה-Client secret משלב 1ג |
| `GMAIL_REFRESH_TOKEN` | ה-Refresh token משלב 1ד |
| `MAIL_FROM` | `nadlanitica@gmail.com` (אפשר לדלג – זו ברירת המחדל) |
| `CONTACT_EMAIL` | `nadlanitica@gmail.com` (אפשר לדלג – זו ברירת המחדל) |
| `ADMIN_KEY` | המפתח משלב 2 |
| `BASE_URL` | הכתובת ש-Render נתן לשירות, למשל `https://nadlanitica.onrender.com` (בלי `/` בסוף) |

> את `BASE_URL` יודעים רק אחרי שהשירות נוצר. אפשר להזין ערך זמני, ואחרי היצירה לתקן לכתובת האמיתית ולשמור – Render מפעיל מחדש לבד. בלי הכתובת הנכונה, הקישורים במיילי האימות לא יעבדו.

## שלב 5: בדיקה אחרי העלייה

1. במסך **Logs** של השירות לחפש `Started NadlaniticaApplication`.
2. לפתוח את הכתובת של האתר ולעבור על העמודים.
3. **מכרזי קרקע ומחיר למשתכן:** לבדוק שהרשימות נטענות. אם לא – כנראה שהאתרים הממשלתיים חוסמים שרתים מחוץ לישראל, וזה בדיוק מה שרצינו לגלות בשלב הזה.
4. **הרשמה:** להירשם עם כתובת מייל אמיתית ולבדוק שמייל האימות מגיע (גם בספאם) ושהקישור בו עובד.
5. **עמוד הלידים:** `/leads.html` עם מפתח הניהול.

## שלב 6: ניטור (חינמי)

האתר עונה בכתובת `/api/health`: ‏`{"status":"UP"}` כשהשרת ומסד הנתונים תקינים, ושגיאה 503 אם המסד לא עונה.

1. **ב-Render:** בשירות, נכנסים ל-**Settings**, ובאזור **Health Checks** משנים את **Health Check Path** ל-`/api/health`. ככה Render לא יעלה גרסה חדשה שלא מצליחה להתחבר למסד.
2. **UptimeRobot** (חינמי, בלי כרטיס): נרשמים ב-`https://uptimerobot.com`, לוחצים **New monitor**, ובוחרים:
   - **Monitor type:** HTTP(s)
   - **URL:** `https://nadlanitica.onrender.com/api/health`
   - **Interval:** 5 minutes
   - **התראות:** למייל `nadlanitica@gmail.com`
3. **התוצאה:**
   - מייל כשהאתר לא עונה, ומייל כשהוא חוזר.
   - הבדיקה כל 5 דקות גם משאירה את השרת ער, אז מבקרים לא מחכים לו להתעורר, והמשימות היומיות רצות בזמן.
   - שירות אחד שרץ כל החודש נכנס ב-750 השעות החינמיות של Render.

**שגיאות בקוד:** שגיאת שרת לא צפויה שולחת מייל עם הפרטים, לכל היותר פעם ביום לכל סוג שגיאה. גם זה דורש את חיבור הג׳ימייל משלב 1.

## שלב 7: משתמש מסד נתונים מוגבל (הרשאה מינימלית)

עד עכשיו האתר התחבר למסד עם משתמש הבעלים (`nadlanitica_owner`), שיכול גם למחוק טבלאות ולשנות את המבנה. אחרי השלב הזה:
- **האתר עצמו** עובד עם משתמש שיכול רק לקרוא ולכתוב שורות.
- **הבעלים** משמש רק לשינויי מבנה, פעם אחת בכל עלייה של השרת.

כך גם באג או פריצה לא יכולים למחוק טבלה.

**א. סיסמה למשתמש החדש:** ב-PowerShell מריצים את הפקודה הבאה, ושומרים את התוצאה במקום בטוח:
```powershell
[guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
```

**ב. ב-Neon:**
1. נכנסים לפרויקט, ובתפריט פותחים **SQL Editor**.
2. מוודאים שבחירת המסד למעלה היא `nadlanitica`.
3. מריצים את הפקודות האלה. במקום `<הסיסמה>` שמים את הסיסמה מסעיף א, בין הגרשיים:
```sql
CREATE ROLE nadlanitica_app LOGIN PASSWORD '<הסיסמה>';
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO nadlanitica_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO nadlanitica_app;
ALTER DEFAULT PRIVILEGES FOR ROLE nadlanitica_owner IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO nadlanitica_app;
```
(יוצרים את המשתמש ב-SQL ולא דרך מסך ה-Roles: משתמשים שנוצרים במסך מקבלים אצל Neon הרשאות ניהול רחבות.)

**ג. ב-Render, במסך Environment,** מוסיפים שני משתנים:
- `PG_APP_USER`: `nadlanitica_app`
- `PG_APP_PASSWORD`: הסיסמה מסעיף א

את `PG_USER` ו-`PG_PASSWORD` **משאירים כמו שהם**: מהם מגיע הבעלים, שמשמש לשינויי מבנה. אחרי השמירה בודקים ש-`/api/health` מחזיר `UP`.

## מגבלות המסלול החינמי

- **השרת נרדם** אחרי 15 דקות בלי ביקורים. המבקר הבא יחכה כדקה–שתיים עד שהוא מתעורר. עם ניטור כל 5 דקות (שלב 6) זה לא קורה.
- **זיכרון 512MB:** האפליקציה מכוונת לזה (נמדד: שיא של כ-450MB בעומס מלא). אם הזיכרון ייגמר, השרת נסגר ו-Render מפעיל אותו מחדש.
- **משימות לילה** (ניקוי, עדכון ריבית בנק ישראל) רצות רק כשהשרת ער – לאתר ניסיוני זה בסדר.

## עדכונים

כל העלאה (push) לענף שנבחר ב-Render מעלה גרסה חדשה לאוויר אוטומטית.

## מעבר לדומיין בעתיד

כשיהיה דומיין: לחבר אותו ב-Render (Settings ← Custom Domains), לעדכן את `BASE_URL`, ולעבור לשליחה דרך Brevo לפי שלב ג בתוכנית העבודה. שום דבר בקוד לא צריך להשתנות.
