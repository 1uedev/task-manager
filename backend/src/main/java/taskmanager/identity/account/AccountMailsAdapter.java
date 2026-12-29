package taskmanager.identity.account;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import taskmanager.identity.AccountMails;

/** The port {@link AccountMails} on top of the account table (TASK-194). */
@Component
class AccountMailsAdapter implements AccountMails {
    private final AccountRepository accounts;

    AccountMailsAdapter(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public java.util.Map<UUID, String> names(java.util.Collection<UUID> accountIds) {
        java.util.Map<UUID, String> names = new java.util.LinkedHashMap<>();
        for (UUID id : new java.util.LinkedHashSet<>(accountIds)) {
            accounts.findById(id).filter(account -> !account.portal()).ifPresent(account -> names.put(id,
                account.displayName() == null || account.displayName().isBlank() ? account.username() : account.displayName()));
        }
        return names;
    }

    @Override
    public Optional<Recipient> recipient(UUID accountId) {
        return accounts.findById(accountId).filter(account -> account.active() && !account.portal() && account.email() != null)
            .map(account -> new Recipient(account.displayName() == null || account.displayName().isBlank() ? account.username()
                : account.displayName(), account.email()));
    }
}
