package com.smart_finance_app.settings

internal data class FaqItem(
    val question: String,
    val answer: String
)
internal object FaqContent {

    fun get(lang: String): List<FaqItem> = when (lang) {
        "es"    -> es
        "fr"    -> fr
        "nl"    -> nl
        "de"    -> de
        "it"    -> it
        "pl"    -> pl
        "zh-TW" -> zhTW
        else    -> en
    }

    private val en = listOf(
        FaqItem(
            question = "Is my financial data safe?",
            answer = "Yes. The app doesn't connect to your bank, so we never ask for your online banking login and can never move money or make payments. We only store the accounts and transactions you enter yourself."
        ),
        FaqItem(
            question = "Can I connect my bank?",
            answer = "Not at the moment. You add your accounts and transactions yourself, so you decide exactly what is recorded."
        ),
        FaqItem(
            question = "How do I add an account?",
            answer = "Go to **Accounts**, tap **Add account**, then enter a name, type, currency and **Starting balance**."
        ),
        FaqItem(
            question = "How do I add a transaction?",
            answer = "Go to **Transactions** and tap **Add transaction**. Choose **Income** or **Expense**, then enter the amount, description, category, date and account. The account balance updates automatically. You need to add an account first."
        ),
        FaqItem(
            question = "How do I edit or delete a transaction?",
            answer = "In **Transactions**, tap the pencil icon next to the transaction. Make your changes and tap **Save changes**, or tap **Delete transaction**."
        ),
        FaqItem(
            question = "My account balance is wrong. How do I fix it?",
            answer = "In **Accounts**, open the account and tap **Adjust balance**, then enter the **Correct balance**. Adjustments change the balance but aren't counted as income or expenses."
        ),
        FaqItem(
            question = "What happens if I delete an account?",
            answer = "In **Accounts**, open the account and tap **Delete account**. It's removed from your accounts and can't be used for new transactions, but its past transactions stay in your history."
        ),
        FaqItem(
            question = "How are amounts in other currencies converted?",
            answer = "Each account has its own currency. The **Dashboard** converts everything into the currency you choose in **Settings**, using the latest exchange rates. If the rates can't be loaded, the **Dashboard** shows a message with a **Retry** button."
        ),
        FaqItem(
            question = "Can I customise my dashboard?",
            answer = "Yes. Tap **Customise** on the **Dashboard** to add or remove charts and switch each chart between full and half width."
        ),
        FaqItem(
            question = "How do I add more charts to the Dashboard?",
            answer = "On the **Dashboard**, tap **+ Charts** to see the charts you can add, then tap **+ Add** next to the one you want."
        ),
        FaqItem(
            question = "How do I delete my user account and all my data?",
            answer = "Go to **Settings**, tap **Profile**, then tap **Delete account**. This permanently deletes your user account and all your data, including your accounts, transactions and budgets. It can't be undone."
        )
    )

    private val es = listOf(
        FaqItem(
            question = "¿Están seguros mis datos financieros?",
            answer = "Sí. La app no se conecta a tu banco, así que nunca te pedimos los datos de acceso de tu banca online y nunca podemos mover dinero ni realizar pagos. Solo guardamos las cuentas y transacciones que introduces tú."
        ),
        FaqItem(
            question = "¿Puedo conectar mi banco?",
            answer = "Por ahora no. Tú añades tus cuentas y transacciones, así decides exactamente qué se registra."
        ),
        FaqItem(
            question = "¿Cómo añado una cuenta?",
            answer = "Ve a **Cuentas**, toca **Añadir cuenta** e introduce un nombre, un tipo, una moneda y el **Saldo inicial**."
        ),
        FaqItem(
            question = "¿Cómo añado una transacción?",
            answer = "Ve a **Transacciones** y toca **Añadir transacción**. Elige **Ingreso** o **Gasto** e introduce el importe, la descripción, la categoría, la fecha y la cuenta. El saldo de la cuenta se actualiza automáticamente. Primero necesitas añadir una cuenta."
        ),
        FaqItem(
            question = "¿Cómo edito o elimino una transacción?",
            answer = "En **Transacciones**, toca el icono del lápiz junto a la transacción. Haz los cambios y toca **Guardar cambios**, o toca **Eliminar transacción**."
        ),
        FaqItem(
            question = "El saldo de mi cuenta no es correcto. ¿Cómo lo arreglo?",
            answer = "En **Cuentas**, abre la cuenta y toca **Ajustar saldo**, luego introduce el **Saldo correcto**. Los ajustes cambian el saldo, pero no se cuentan como ingresos ni gastos."
        ),
        FaqItem(
            question = "¿Qué pasa si elimino una cuenta?",
            answer = "En **Cuentas**, abre la cuenta y toca **Eliminar cuenta**. Desaparece de tus cuentas y no se puede usar para nuevas transacciones, pero sus transacciones anteriores se mantienen en tu historial."
        ),
        FaqItem(
            question = "¿Cómo se convierten los importes en otras monedas?",
            answer = "Cada cuenta tiene su propia moneda. **Inicio** convierte todo a la moneda que elijas en **Ajustes**, usando los tipos de cambio más recientes. Si no se pueden cargar los tipos, **Inicio** muestra un mensaje con un botón **Reintentar**."
        ),
        FaqItem(
            question = "¿Puedo personalizar mi panel?",
            answer = "Sí. Toca **Personalizar** en **Inicio** para añadir o quitar gráficos y cambiar cada gráfico entre ancho completo y medio ancho."
        ),
        FaqItem(
            question = "¿Cómo añado más gráficos al panel?",
            answer = "En **Inicio**, toca **+ Gráficos** para ver los gráficos que puedes añadir y luego toca **+ Añadir** junto al que quieras."
        ),
        FaqItem(
            question = "¿Cómo elimino mi cuenta de usuario y todos mis datos?",
            answer = "Ve a **Ajustes**, toca **Perfil** y luego **Eliminar cuenta**. Se eliminarán de forma permanente tu cuenta de usuario y todos tus datos, incluidas tus cuentas, transacciones y presupuestos. No se puede deshacer."
        )
    )

    private val fr = listOf(
        FaqItem(
            question = "Mes données financières sont-elles en sécurité ?",
            answer = "Oui. L'app ne se connecte pas à votre banque : nous ne vous demandons jamais vos identifiants de banque en ligne et nous ne pouvons jamais déplacer d'argent ni effectuer de paiements. Nous enregistrons uniquement les comptes et les transactions que vous saisissez vous-même."
        ),
        FaqItem(
            question = "Puis-je connecter ma banque ?",
            answer = "Pas pour le moment. Vous ajoutez vous-même vos comptes et vos transactions, vous décidez donc exactement de ce qui est enregistré."
        ),
        FaqItem(
            question = "Comment ajouter un compte ?",
            answer = "Allez dans **Comptes**, appuyez sur **Ajouter un compte**, puis saisissez un nom, un type, une devise et le **Solde initial**."
        ),
        FaqItem(
            question = "Comment ajouter une transaction ?",
            answer = "Allez dans **Transactions** et appuyez sur **Ajouter une transaction**. Choisissez **Revenu** ou **Dépense**, puis saisissez le montant, la description, la catégorie, la date et le compte. Le solde du compte est mis à jour automatiquement. Vous devez d'abord ajouter un compte."
        ),
        FaqItem(
            question = "Comment modifier ou supprimer une transaction ?",
            answer = "Dans **Transactions**, appuyez sur l'icône du crayon à côté de la transaction. Faites vos modifications et appuyez sur **Enregistrer les modifications**, ou appuyez sur **Supprimer la transaction**."
        ),
        FaqItem(
            question = "Le solde de mon compte est faux. Comment le corriger ?",
            answer = "Dans **Comptes**, ouvrez le compte et appuyez sur **Ajuster le solde**, puis saisissez le **Solde correct**. Les ajustements modifient le solde mais ne sont pas comptés comme des revenus ou des dépenses."
        ),
        FaqItem(
            question = "Que se passe-t-il si je supprime un compte ?",
            answer = "Dans **Comptes**, ouvrez le compte et appuyez sur **Supprimer le compte**. Il disparaît de vos comptes et ne peut plus être utilisé pour de nouvelles transactions, mais ses transactions passées restent dans votre historique."
        ),
        FaqItem(
            question = "Comment les montants dans d'autres devises sont-ils convertis ?",
            answer = "Chaque compte a sa propre devise. **Accueil** convertit tout dans la devise choisie dans **Paramètres**, selon les derniers taux de change. Si les taux ne peuvent pas être chargés, **Accueil** affiche un message avec un bouton **Réessayer**."
        ),
        FaqItem(
            question = "Puis-je personnaliser mon tableau de bord ?",
            answer = "Oui. Appuyez sur **Personnaliser** dans **Accueil** pour ajouter ou retirer des graphiques et passer chaque graphique en pleine largeur ou en demi-largeur."
        ),
        FaqItem(
            question = "Comment ajouter d'autres graphiques au tableau de bord ?",
            answer = "Dans **Accueil**, appuyez sur **+ Graphiques** pour voir les graphiques disponibles, puis appuyez sur **+ Ajouter** à côté de celui que vous voulez."
        ),
        FaqItem(
            question = "Comment supprimer mon compte utilisateur et toutes mes données ?",
            answer = "Allez dans **Paramètres**, appuyez sur **Profil**, puis sur **Supprimer le compte**. Votre compte utilisateur et toutes vos données, y compris vos comptes, transactions et budgets, seront définitivement supprimés. Cette action est irréversible."
        )
    )

    private val nl = listOf(
        FaqItem(
            question = "Zijn mijn financiële gegevens veilig?",
            answer = "Ja. De app maakt geen verbinding met je bank, dus we vragen nooit om je inloggegevens voor internetbankieren en kunnen nooit geld verplaatsen of betalingen doen. We bewaren alleen de rekeningen en transacties die je zelf invoert."
        ),
        FaqItem(
            question = "Kan ik mijn bank koppelen?",
            answer = "Op dit moment niet. Je voegt je rekeningen en transacties zelf toe, zodat je precies bepaalt wat er wordt vastgelegd."
        ),
        FaqItem(
            question = "Hoe voeg ik een rekening toe?",
            answer = "Ga naar **Rekeningen**, tik op **Rekening toevoegen** en vul een naam, type, valuta en **Beginsaldo** in."
        ),
        FaqItem(
            question = "Hoe voeg ik een transactie toe?",
            answer = "Ga naar **Transacties** en tik op **Transactie toevoegen**. Kies **Inkomsten** of **Uitgave** en vul het bedrag, de omschrijving, de categorie, de datum en de rekening in. Het saldo van de rekening wordt automatisch bijgewerkt. Je moet eerst een rekening toevoegen."
        ),
        FaqItem(
            question = "Hoe bewerk of verwijder ik een transactie?",
            answer = "Tik in **Transacties** op het potloodpictogram naast de transactie. Breng je wijzigingen aan en tik op **Wijzigingen opslaan**, of tik op **Transactie verwijderen**."
        ),
        FaqItem(
            question = "Het saldo van mijn rekening klopt niet. Hoe los ik dat op?",
            answer = "Open in **Rekeningen** de rekening en tik op **Saldo aanpassen**. Vul daarna het **Correct saldo** in. Aanpassingen veranderen het saldo, maar tellen niet mee als inkomsten of uitgaven."
        ),
        FaqItem(
            question = "Wat gebeurt er als ik een rekening verwijder?",
            answer = "Open in **Rekeningen** de rekening en tik op **Rekening verwijderen**. De rekening verdwijnt uit je rekeningen en kan niet meer worden gebruikt voor nieuwe transacties, maar eerdere transacties blijven in je geschiedenis staan."
        ),
        FaqItem(
            question = "Hoe worden bedragen in andere valuta omgerekend?",
            answer = "Elke rekening heeft een eigen valuta. Het **Dashboard** rekent alles om naar de valuta die je kiest in **Instellingen**, met de meest recente wisselkoersen. Als de koersen niet geladen kunnen worden, toont het **Dashboard** een melding met een knop **Opnieuw proberen**."
        ),
        FaqItem(
            question = "Kan ik mijn dashboard aanpassen?",
            answer = "Ja. Tik op **Aanpassen** op het **Dashboard** om grafieken toe te voegen of te verwijderen en elke grafiek op volledige of halve breedte te zetten."
        ),
        FaqItem(
            question = "Hoe voeg ik meer grafieken toe aan het dashboard?",
            answer = "Tik op het **Dashboard** op **+ Grafieken** om de grafieken te zien die je kunt toevoegen en tik daarna op **+ Toevoegen** naast de grafiek die je wilt."
        ),
        FaqItem(
            question = "Hoe verwijder ik mijn gebruikersaccount en al mijn gegevens?",
            answer = "Ga naar **Instellingen**, tik op **Profiel** en daarna op **Account verwijderen**. Je gebruikersaccount en al je gegevens, inclusief je rekeningen, transacties en budgetten, worden permanent verwijderd. Dit kan niet ongedaan worden gemaakt."
        )
    )

    private val de = listOf(
        FaqItem(
            question = "Sind meine Finanzdaten sicher?",
            answer = "Ja. Die App verbindet sich nicht mit deiner Bank. Wir fragen also nie nach deinen Onlinebanking-Zugangsdaten und können niemals Geld bewegen oder Zahlungen ausführen. Wir speichern nur die Konten und Transaktionen, die du selbst eingibst."
        ),
        FaqItem(
            question = "Kann ich meine Bank verknüpfen?",
            answer = "Im Moment nicht. Du fügst deine Konten und Transaktionen selbst hinzu und entscheidest so genau, was erfasst wird."
        ),
        FaqItem(
            question = "Wie füge ich ein Konto hinzu?",
            answer = "Gehe zu **Konten**, tippe auf **Konto hinzufügen** und gib einen Namen, einen Typ, eine Währung und den **Anfangssaldo** ein."
        ),
        FaqItem(
            question = "Wie füge ich eine Transaktion hinzu?",
            answer = "Gehe zu **Transaktionen** und tippe auf **Transaktion hinzufügen**. Wähle **Einnahme** oder **Ausgabe** und gib Betrag, Beschreibung, Kategorie, Datum und Konto ein. Der Kontostand wird automatisch aktualisiert. Du musst zuerst ein Konto hinzufügen."
        ),
        FaqItem(
            question = "Wie bearbeite oder lösche ich eine Transaktion?",
            answer = "Tippe in **Transaktionen** auf das Stiftsymbol neben der Transaktion. Nimm deine Änderungen vor und tippe auf **Änderungen speichern** oder tippe auf **Transaktion löschen**."
        ),
        FaqItem(
            question = "Mein Kontostand stimmt nicht. Wie korrigiere ich ihn?",
            answer = "Öffne das Konto in **Konten** und tippe auf **Kontostand anpassen**. Gib dann unter **Korrekter Kontostand** den richtigen Betrag ein. Anpassungen ändern den Kontostand, zählen aber nicht als Einnahmen oder Ausgaben."
        ),
        FaqItem(
            question = "Was passiert, wenn ich ein Konto lösche?",
            answer = "Öffne das Konto in **Konten** und tippe auf **Konto löschen**. Es wird aus deinen Konten entfernt und kann nicht mehr für neue Transaktionen verwendet werden, aber seine bisherigen Transaktionen bleiben in deinem Verlauf."
        ),
        FaqItem(
            question = "Wie werden Beträge in anderen Währungen umgerechnet?",
            answer = "Jedes Konto hat eine eigene Währung. Das **Dashboard** rechnet alles mit den neuesten Wechselkursen in die Währung um, die du in den **Einstellungen** wählst. Wenn die Kurse nicht geladen werden können, zeigt das **Dashboard** eine Meldung mit der Schaltfläche **Erneut versuchen**."
        ),
        FaqItem(
            question = "Kann ich mein Dashboard anpassen?",
            answer = "Ja. Tippe auf dem **Dashboard** auf **Anpassen**, um Diagramme hinzuzufügen oder zu entfernen und jedes Diagramm zwischen voller und halber Breite umzuschalten."
        ),
        FaqItem(
            question = "Wie füge ich dem Dashboard weitere Diagramme hinzu?",
            answer = "Tippe auf dem **Dashboard** auf **+ Diagramme**, um die verfügbaren Diagramme zu sehen, und tippe dann neben dem gewünschten Diagramm auf **+ Hinzufügen**."
        ),
        FaqItem(
            question = "Wie lösche ich mein Benutzerkonto und alle meine Daten?",
            answer = "Gehe zu **Einstellungen**, tippe auf **Profil** und dann auf **Konto löschen**. Dein Benutzerkonto und alle deine Daten, einschließlich deiner Konten, Transaktionen und Budgets, werden dauerhaft gelöscht. Dies kann nicht rückgängig gemacht werden."
        )
    )

    private val it = listOf(
        FaqItem(
            question = "I miei dati finanziari sono al sicuro?",
            answer = "Sì. L'app non si collega alla tua banca, quindi non ti chiediamo mai le credenziali del tuo home banking e non possiamo mai spostare denaro né effettuare pagamenti. Salviamo solo i conti e le transazioni che inserisci tu."
        ),
        FaqItem(
            question = "Posso collegare la mia banca?",
            answer = "Al momento no. Aggiungi tu i tuoi conti e le tue transazioni, così decidi esattamente cosa viene registrato."
        ),
        FaqItem(
            question = "Come aggiungo un conto?",
            answer = "Vai su **Conti**, tocca **Aggiungi conto** e inserisci nome, tipo, valuta e **Saldo iniziale**."
        ),
        FaqItem(
            question = "Come aggiungo una transazione?",
            answer = "Vai su **Transazioni** e tocca **Aggiungi transazione**. Scegli **Entrata** o **Spesa**, poi inserisci importo, descrizione, categoria, data e conto. Il saldo del conto si aggiorna automaticamente. Prima devi aggiungere un conto."
        ),
        FaqItem(
            question = "Come modifico o elimino una transazione?",
            answer = "In **Transazioni**, tocca l'icona della matita accanto alla transazione. Apporta le modifiche e tocca **Salva modifiche**, oppure tocca **Elimina transazione**."
        ),
        FaqItem(
            question = "Il saldo del mio conto è sbagliato. Come lo correggo?",
            answer = "In **Conti**, apri il conto e tocca **Rettifica saldo**, poi inserisci il **Saldo corretto**. Le rettifiche cambiano il saldo ma non vengono conteggiate come entrate o spese."
        ),
        FaqItem(
            question = "Cosa succede se elimino un conto?",
            answer = "In **Conti**, apri il conto e tocca **Elimina conto**. Viene rimosso dai tuoi conti e non può più essere usato per nuove transazioni, ma le sue transazioni passate restano nella tua cronologia."
        ),
        FaqItem(
            question = "Come vengono convertiti gli importi in altre valute?",
            answer = "Ogni conto ha la propria valuta. La **Dashboard** converte tutto nella valuta che scegli nelle **Impostazioni**, usando i tassi di cambio più recenti. Se non è possibile caricare i tassi, la **Dashboard** mostra un messaggio con il pulsante **Riprova**."
        ),
        FaqItem(
            question = "Posso personalizzare la mia dashboard?",
            answer = "Sì. Tocca **Personalizza** nella **Dashboard** per aggiungere o rimuovere grafici e impostare ogni grafico a larghezza intera o a metà."
        ),
        FaqItem(
            question = "Come aggiungo altri grafici alla Dashboard?",
            answer = "Nella **Dashboard**, tocca **+ Grafici** per vedere i grafici che puoi aggiungere, poi tocca **+ Aggiungi** accanto a quello che desideri."
        ),
        FaqItem(
            question = "Come elimino il mio account utente e tutti i miei dati?",
            answer = "Vai su **Impostazioni**, tocca **Profilo** e poi **Elimina account**. Il tuo account utente e tutti i tuoi dati, inclusi conti, transazioni e budget, verranno eliminati definitivamente. L'operazione non può essere annullata."
        )
    )

    private val pl = listOf(
        FaqItem(
            question = "Czy moje dane finansowe są bezpieczne?",
            answer = "Tak. Aplikacja nie łączy się z Twoim bankiem, więc nigdy nie prosimy o dane logowania do bankowości internetowej i nigdy nie możemy przenosić pieniędzy ani dokonywać płatności. Przechowujemy tylko konta i transakcje, które sam wprowadzasz."
        ),
        FaqItem(
            question = "Czy mogę połączyć swój bank?",
            answer = "Obecnie nie. Konta i transakcje dodajesz samodzielnie, więc to Ty decydujesz, co zostanie zapisane."
        ),
        FaqItem(
            question = "Jak dodać konto?",
            answer = "Przejdź do **Konta**, dotknij **Dodaj konto**, a następnie wpisz nazwę, typ, walutę i **Saldo początkowe**."
        ),
        FaqItem(
            question = "Jak dodać transakcję?",
            answer = "Przejdź do **Transakcje** i dotknij **Dodaj transakcję**. Wybierz **Przychód** lub **Wydatek**, a następnie wpisz kwotę, opis, kategorię, datę i konto. Saldo konta zaktualizuje się automatycznie. Najpierw musisz dodać konto."
        ),
        FaqItem(
            question = "Jak edytować lub usunąć transakcję?",
            answer = "W widoku **Transakcje** dotknij ikony ołówka obok transakcji. Wprowadź zmiany i dotknij **Zapisz zmiany** albo dotknij **Usuń transakcję**."
        ),
        FaqItem(
            question = "Saldo mojego konta jest nieprawidłowe. Jak to poprawić?",
            answer = "W widoku **Konta** otwórz konto i dotknij **Skoryguj saldo**, a następnie wpisz **Prawidłowe saldo**. Korekty zmieniają saldo, ale nie są liczone jako przychody ani wydatki."
        ),
        FaqItem(
            question = "Co się stanie, jeśli usunę konto?",
            answer = "W widoku **Konta** otwórz konto i dotknij **Usuń konto**. Zniknie ono z listy kont i nie będzie można go używać do nowych transakcji, ale jego wcześniejsze transakcje pozostaną w historii."
        ),
        FaqItem(
            question = "Jak przeliczane są kwoty w innych walutach?",
            answer = "Każde konto ma własną walutę. **Panel główny** przelicza wszystko na walutę wybraną w sekcji **Ustawienia** według najnowszych kursów wymiany. Jeśli nie można załadować kursów, **Panel główny** wyświetla komunikat z przyciskiem **Spróbuj ponownie**."
        ),
        FaqItem(
            question = "Czy mogę dostosować panel główny?",
            answer = "Tak. W widoku **Panel główny** dotknij **Dostosuj**, aby dodawać lub usuwać wykresy i przełączać każdy wykres między pełną a połową szerokości."
        ),
        FaqItem(
            question = "Jak dodać więcej wykresów do panelu głównego?",
            answer = "W widoku **Panel główny** dotknij **+ Wykresy**, aby zobaczyć wykresy, które możesz dodać, a następnie dotknij **+ Dodaj** obok wybranego wykresu."
        ),
        FaqItem(
            question = "Jak usunąć konto użytkownika i wszystkie moje dane?",
            answer = "Przejdź do **Ustawienia**, dotknij **Profil**, a następnie **Usuń konto**. Twoje konto użytkownika i wszystkie dane, w tym konta, transakcje i budżety, zostaną trwale usunięte. Tej operacji nie można cofnąć."
        )
    )

    private val zhTW = listOf(
        FaqItem(
            question = "我的財務資料安全嗎？",
            answer = "安全。本應用程式不會連結您的銀行，因此我們絕不會要求您的網路銀行登入資料，也永遠無法移動資金或進行付款。我們只會儲存您自行輸入的帳戶和交易記錄。"
        ),
        FaqItem(
            question = "我可以連結我的銀行嗎？",
            answer = "目前無法。您可以自行新增帳戶和交易，由您決定要記錄哪些內容。"
        ),
        FaqItem(
            question = "如何新增帳戶？",
            answer = "前往「**帳戶**」，點擊「**新增帳戶**」，然後輸入名稱、類型、貨幣和「**期初餘額**」。"
        ),
        FaqItem(
            question = "如何新增交易？",
            answer = "前往「**交易記錄**」並點擊「**新增交易**」。選擇「**收入**」或「**支出**」，然後輸入金額、描述、類別、日期和帳戶。帳戶餘額會自動更新。您需要先新增帳戶。"
        ),
        FaqItem(
            question = "如何編輯或刪除交易？",
            answer = "在「**交易記錄**」中，點擊該筆交易旁的鉛筆圖示。修改後點擊「**儲存變更**」，或點擊「**刪除交易**」。"
        ),
        FaqItem(
            question = "我的帳戶餘額不正確，該如何修正？",
            answer = "在「**帳戶**」中開啟該帳戶並點擊「**調整餘額**」，然後輸入「**正確餘額**」。調整會改變餘額，但不會計入收入或支出。"
        ),
        FaqItem(
            question = "刪除帳戶後會發生什麼事？",
            answer = "在「**帳戶**」中開啟該帳戶並點擊「**刪除帳戶**」。該帳戶會從您的帳戶列表中移除，也無法再用於新增交易，但過去的交易仍會保留在您的記錄中。"
        ),
        FaqItem(
            question = "其他貨幣的金額如何換算？",
            answer = "每個帳戶都有自己的貨幣。「**主頁**」會依最新匯率將所有金額換算成您在「**設定**」中選擇的貨幣。若無法取得匯率，「**主頁**」會顯示提示訊息和「**重試**」按鈕。"
        ),
        FaqItem(
            question = "我可以自訂儀表板嗎？",
            answer = "可以。在「**主頁**」點擊「**自訂**」即可新增或移除圖表，並將每個圖表切換為全寬或半寬。"
        ),
        FaqItem(
            question = "如何在主頁新增更多圖表？",
            answer = "在「**主頁**」點擊「**+ 圖表**」查看可新增的圖表，然後點擊想要的圖表旁的「**+ 新增**」。"
        ),
        FaqItem(
            question = "如何刪除我的使用者帳戶及所有資料？",
            answer = "前往「**設定**」，點擊「**個人資料**」，再點擊「**刪除帳戶**」。這將永久刪除您的使用者帳戶及所有資料，包括您的帳戶、交易記錄和預算。此操作無法復原。"
        )
    )
}