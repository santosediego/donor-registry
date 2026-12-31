import type { Donor } from '../../api/donors'
import { formatBloodType, formatCpf, formatPhone, initials, orDash } from './format'

const COLUMNS = ['Nome', 'CPF', 'RG', 'Grupo', 'Cidade']

/** The column name inside a card. Hidden from screen readers, which already have the column header. */
function Label({ children }: { children: string }) {
  return (
    <span className="cell-label" aria-hidden="true">
      {children}
    </span>
  )
}

/**
 * One structure for both widths: on a narrow screen donor-cards.css turns each row into a card. The roles
 * are written out because a browser drops them from a table whose "display" changes.
 * Every value comes from the server and is shown as text, never as HTML.
 */
export function DonorTable({ donors }: { donors: Donor[] }) {
  return (
    <table className="donors" role="table">
      <caption className="visually-hidden">Lista de doadores</caption>
      <thead role="rowgroup">
        <tr role="row">
          {COLUMNS.map((column) => (
            <th key={column} role="columnheader" scope="col">
              {column}
            </th>
          ))}
        </tr>
      </thead>
      <tbody role="rowgroup">
        {donors.map((donor) => (
          <tr key={donor.id} role="row">
            <td role="cell">
              <div className="donor">
                <span className="initials" aria-hidden="true">
                  {initials(donor.name)}
                </span>
                <div className="donor-text">
                  <div className="donor-name">{donor.name}</div>
                  <div className="donor-phone">{formatPhone(donor.phone)}</div>
                </div>
              </div>
            </td>
            <td role="cell">
              <Label>CPF</Label>
              <span className="mono cpf">{formatCpf(donor.cpf)}</span>
            </td>
            <td role="cell">
              <Label>RG</Label>
              <span className="mono rg">{orDash(donor.rg)}</span>
            </td>
            <td role="cell">
              <Label>Grupo</Label>
              {/* The badge is for a blood type, not for the lack of one */}
              <span className={donor.bloodType ? 'blood' : undefined}>{formatBloodType(donor.bloodType)}</span>
            </td>
            <td role="cell">
              <Label>Cidade</Label>
              <span>{orDash(donor.city)}</span>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}
