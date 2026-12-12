"use client";

import { useId, useState, type FormEvent } from "react";
import { DownloadIcon, UploadIcon } from "lucide-react";
import { toast } from "sonner";
import { ProductImportCard } from "@/components/admin/product-import-card";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { ApiError } from "@/lib/api/problem";
import {
  type AdminProduct,
  type ProductInput,
  productsCsvUrl,
  useAdminProducts,
  useCreateProduct,
  useUpdateProduct,
} from "@/lib/queries";
import { formatPrice } from "@/lib/money";
import { useI18n } from "@/i18n/provider";

/**
 * A typical master maintenance screen: search, a list, and one form that adds or edits. Products
 * are never deleted; "Selling" off hides one from the shop and keeps old carts valid.
 */
export function AdminProductsView() {
  const { m, format } = useI18n();
  const t = m.admin.products;
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<AdminProduct | "new" | null>(null);
  const [importing, setImporting] = useState(false);
  const products = useAdminProducts(query, page);

  if (products.isError) {
    const forbidden = products.error instanceof ApiError && products.error.status === 403;
    return (
      <Alert variant="destructive">
        <AlertDescription>{forbidden ? t.forbidden : products.error.message}</AlertDescription>
      </Alert>
    );
  }

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="text-2xl font-semibold tracking-tight">{m.admin.sections.products}</h1>
        <form
          role="search"
          className="ml-auto flex gap-2"
          onSubmit={(event) => {
            event.preventDefault();
            const q = new FormData(event.currentTarget).get("q");
            setQuery(typeof q === "string" ? q.trim() : "");
            setPage(0);
          }}
        >
          <Input
            name="q"
            type="search"
            aria-label={t.searchLabel}
            placeholder={t.searchPlaceholder}
            className="w-48"
          />
          <Button type="submit" variant="outline">
            {m.admin.search}
          </Button>
        </form>
        <a href={productsCsvUrl} download className={buttonVariants({ variant: "outline" })}>
          <DownloadIcon aria-hidden />
          {t.exportCsv}
        </a>
        <Button variant="outline" onClick={() => setImporting(true)}>
          <UploadIcon aria-hidden />
          {t.importCsv}
        </Button>
        <Button onClick={() => setEditing("new")}>{t.new}</Button>
      </div>

      {importing && <ProductImportCard onDone={() => setImporting(false)} />}

      {editing && (
        <ProductForm
          key={editing === "new" ? "new" : `${editing.id}:${editing.version}`}
          product={editing === "new" ? undefined : editing}
          onDone={() => setEditing(null)}
        />
      )}

      {products.isPending ? (
        <Skeleton className="h-48" />
      ) : products.data.content.length === 0 ? (
        <p className="text-sm text-muted-foreground">{query ? t.noMatch(query) : t.none}</p>
      ) : (
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>SKU</TableHead>
              <TableHead>{m.admin.name}</TableHead>
              <TableHead className="text-right">{t.price}</TableHead>
              <TableHead>{m.admin.status}</TableHead>
              <TableHead className="text-right">{t.updated}</TableHead>
              <TableHead />
            </TableRow>
          </TableHeader>
          <TableBody>
            {products.data.content.map((product) => (
              <TableRow key={product.id}>
                <TableCell className="font-mono text-xs">{product.sku}</TableCell>
                <TableCell className="font-medium">{product.name}</TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatPrice(product.price)}
                </TableCell>
                <TableCell>
                  <Badge variant={product.active ? "secondary" : "outline"}>
                    {product.active ? t.selling : t.stopped}
                  </Badge>
                </TableCell>
                <TableCell className="text-right">{format.dateTime(product.updatedAt)}</TableCell>
                <TableCell className="text-right">
                  <Button
                    variant="outline"
                    size="sm"
                    aria-label={t.edit(product.sku)}
                    onClick={() => setEditing(product)}
                  >
                    {m.common.edit}
                  </Button>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}

      {products.data && products.data.totalPages > 1 && (
        <div className="flex items-center justify-end gap-2 text-sm text-muted-foreground">
          {t.count(products.data.totalElements)}
          <Button variant="outline" disabled={page === 0} onClick={() => setPage(page - 1)}>
            {m.admin.previous}
          </Button>
          <Button
            variant="outline"
            disabled={page + 1 >= products.data.totalPages}
            onClick={() => setPage(page + 1)}
          >
            {m.admin.next}
          </Button>
        </div>
      )}
    </div>
  );
}

/** Adds a product, or edits one with the version it was loaded at (optimistic locking). */
function ProductForm({ product, onDone }: { product?: AdminProduct; onDone: () => void }) {
  const { m } = useI18n();
  const t = m.admin.products;
  const create = useCreateProduct();
  const update = useUpdateProduct();
  const mutation = product ? update : create;
  const error = mutation.error ?? undefined;
  const conflict = error instanceof ApiError && error.status === 409;

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const body: ProductInput = {
      sku: String(form.get("sku")).trim().toUpperCase(),
      name: String(form.get("name")),
      // An empty box is not 0: NaN fails the generated schema as "Required."
      price: form.get("price") === "" ? Number.NaN : Number(form.get("price")),
      active: form.get("active") === "on",
    };
    const onSuccess = (saved: AdminProduct) => {
      toast.success(t.saved(saved.sku));
      onDone();
    };
    if (product) {
      update.mutate({ ...body, id: product.id, version: product.version }, { onSuccess });
    } else {
      create.mutate(body, { onSuccess });
    }
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle>{product ? t.edit(product.sku) : t.new}</CardTitle>
        <CardDescription>{t.neverDeleted}</CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={submit} noValidate aria-label={product ? t.editLabel : t.new}>
          <FieldGroup>
            <TextField
              name="sku"
              label="SKU"
              hint={t.skuHint}
              defaultValue={product?.sku}
              error={error}
            />
            <TextField
              name="name"
              label={m.admin.name}
              defaultValue={product?.name}
              error={error}
            />
            <TextField
              name="price"
              label={t.priceYen}
              type="number"
              min={0}
              max={10_000_000}
              defaultValue={product?.price}
              error={error}
            />
            <label className="flex items-center gap-2 text-sm">
              <input type="checkbox" name="active" defaultChecked={product?.active ?? true} />
              {t.selling}
            </label>
            {error && !(error instanceof ApiError && error.problem.errors) && (
              <Alert variant="destructive">
                <AlertDescription>{error.message}</AlertDescription>
              </Alert>
            )}
            <div className="flex gap-2">
              <Button type="submit" disabled={mutation.isPending}>
                {product ? m.common.save : t.add}
              </Button>
              <Button type="button" variant="outline" onClick={onDone}>
                {conflict && product ? t.closeAndReload : m.common.cancel}
              </Button>
            </div>
          </FieldGroup>
        </form>
      </CardContent>
    </Card>
  );
}

function TextField({
  name,
  label,
  hint,
  error,
  ...input
}: {
  name: string;
  label: string;
  hint?: string;
  error?: Error;
} & Pick<React.ComponentProps<"input">, "type" | "min" | "max" | "defaultValue">) {
  const id = useId();
  const message = error instanceof ApiError ? error.fieldError(name) : undefined;
  return (
    <Field data-invalid={!!message}>
      <FieldLabel htmlFor={id}>{label}</FieldLabel>
      <Input id={id} name={name} required aria-invalid={!!message} {...input} />
      {message ? (
        <FieldError>{message}</FieldError>
      ) : (
        hint && <FieldDescription>{hint}</FieldDescription>
      )}
    </Field>
  );
}
