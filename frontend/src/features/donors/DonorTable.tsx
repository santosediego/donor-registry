import type { Donor } from '../../api/donors'
import { formatBloodType, formatCpf, formatPhone, initials, orDash } from './format'

/** Every value comes from the server and is shown as text, never as HTML. */
export function DonorTable({ donors }: { donors: Donor[] }) {
  return (
    <table className="donors">
      <caption className="visually-hidden">Lista de doadores</caption>
      <thead>
        <tr>
          <th scope="col">Nome</th>
          <th scope="col">CPF</th>
          <th scope="col">RG</th>
          <th scope="col">Grupo</th>
          <th scope="col">Cidade</th>
        </tr>
      </thead>
      <tbody>
        {donors.map((donor) => (
          <tr key={donor.id}>
            <td>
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
            <td className="mono">{formatCpf(donor.cpf)}</td>
            <td className="mono">{orDash(donor.rg)}</td>
            <td>
              <span className="blood">{formatBloodType(donor.bloodType)}</span>
            </td>
            <td>{orDash(donor.city)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}
