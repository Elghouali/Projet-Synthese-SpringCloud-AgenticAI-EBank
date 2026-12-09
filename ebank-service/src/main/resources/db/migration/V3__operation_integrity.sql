-- Local constraints only: no cross-service database foreign keys.
-- Deferred references allow account and creation history to be inserted in one transaction.
ALTER TABLE account_operations
  ADD CONSTRAINT fk_operation_source FOREIGN KEY (source_id)
    REFERENCES bank_accounts(id) DEFERRABLE INITIALLY DEFERRED,
  ADD CONSTRAINT fk_operation_destination FOREIGN KEY (destination_id)
    REFERENCES bank_accounts(id) DEFERRABLE INITIALLY DEFERRED,
  ADD CONSTRAINT ck_operation_type CHECK (operation_type IN ('CREATED','DEPOSIT','WITHDRAW','TRANSFER')),
  ADD CONSTRAINT ck_operation_destination CHECK (
    (operation_type = 'TRANSFER' AND destination_id IS NOT NULL AND source_id <> destination_id)
    OR (operation_type <> 'TRANSFER' AND destination_id IS NULL)
  ),
  ADD CONSTRAINT ck_operation_positive_amount CHECK (operation_type = 'CREATED' OR amount > 0);
