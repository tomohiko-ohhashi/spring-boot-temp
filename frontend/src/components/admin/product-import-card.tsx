"use client";

import { useId, useState } from "react";
import { toast } from "sonner";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Field, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { ApiError } from "@/lib/api/problem";
import { type ProductImportResult, useImportProducts } from "@/lib/queries";
import { useI18n } from "@/i18n/provider";

/**
 * Picks a CSV file, has the server check it (a dry run) and shows what would change or what to fix;
 * only then can it be imported. The server does the same checks again when importing.
 */
export function ProductImportCard({ onDone }: { onDone: () => void }) {
  const { m } = useI18n();
  const t = m.admin.products;
  const id = useId();
  const [file, setFile] = useState<File | null>(null);
  const [plan, setPlan] = useState<ProductImportResult | null>(null);
  const check = useImportProducts();
  const save = useImportProducts();
  const failure = check.error ?? save.error ?? undefined;
  const fileError = failure instanceof ApiError ? failure.fieldError("file") : undefined;
  const changes = plan ? plan.created + plan.updated : 0;

  function pick(picked: File | undefined) {
    setFile(picked ?? null);
    setPlan(null);
    save.reset();
    if (picked) {
      check.mutate({ file: picked, dryRun: true }, { onSuccess: setPlan });
    }
  }

  function importFile() {
    if (!file) return;
    save.mutate(
      { file, dryRun: false },
      {
        onSuccess: (result) => {
          if (result.applied) {
            toast.success(t.imported(result.created, result.updated));
            onDone();
          } else {
            // Someone changed the master since the check; show the new answer.
            setPlan(result);
          }
        },
      },
    );
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t.importTitle}</CardTitle>
        <CardDescription>{t.importText}</CardDescription>
      </CardHeader>
      <CardContent>
        <FieldGroup>
          <Field data-invalid={!!fileError}>
            <FieldLabel htmlFor={id}>{t.file}</FieldLabel>
            <Input
              id={id}
              type="file"
              accept=".csv,text/csv"
              aria-invalid={!!fileError}
              onChange={(event) => pick(event.currentTarget.files?.[0])}
            />
            {fileError && <FieldError>{fileError}</FieldError>}
          </Field>

          {check.isPending && <p className="text-sm text-muted-foreground">{t.checking}</p>}
          {failure && !fileError && (
            <Alert variant="destructive">
              <AlertDescription>{failure.message}</AlertDescription>
            </Alert>
          )}

          {plan && (
            <div className="flex flex-col gap-3" aria-live="polite">
              <p className="text-sm">{t.plan(plan)}</p>
              {plan.errorCount > 0 ? (
                <>
                  <Alert variant="destructive">
                    <AlertDescription>{t.errors(plan.errorCount)}</AlertDescription>
                  </Alert>
                  <Table aria-label={t.problem}>
                    <TableHeader>
                      <TableRow>
                        <TableHead className="text-right">{t.line}</TableHead>
                        <TableHead>SKU</TableHead>
                        <TableHead>{t.column}</TableHead>
                        <TableHead>{t.problem}</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {plan.errors.map((error, index) => (
                        <TableRow key={index}>
                          <TableCell className="text-right tabular-nums">{error.line}</TableCell>
                          <TableCell className="font-mono text-xs">{error.sku}</TableCell>
                          <TableCell className="font-mono text-xs">{error.field}</TableCell>
                          <TableCell>{error.message}</TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                  {plan.errorCount > plan.errors.length && (
                    <p className="text-sm text-muted-foreground">
                      {t.moreErrors(plan.errorCount - plan.errors.length)}
                    </p>
                  )}
                </>
              ) : (
                changes === 0 && <p className="text-sm text-muted-foreground">{t.nothingToDo}</p>
              )}
            </div>
          )}

          <div className="flex gap-2">
            <Button
              type="button"
              disabled={!plan || plan.errorCount > 0 || changes === 0 || save.isPending}
              onClick={importFile}
            >
              {save.isPending ? t.importing : t.import(changes)}
            </Button>
            <Button type="button" variant="outline" onClick={onDone}>
              {m.common.cancel}
            </Button>
          </div>
        </FieldGroup>
      </CardContent>
    </Card>
  );
}
