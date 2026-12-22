#!/usr/bin/env bash
# Looks for personal data in the logs of the compose stack (proxy, db and app). It only reads.
# No value is written in this file, and no value found is printed: only its position in your list.
set -Eeuo pipefail
# Anything unexpected is "could not check" (2), never "found" (1) or "clean" (0)
trap 'exit 2' ERR

usage() {
	cat >&2 <<'USAGE'
Uso: check-logs.sh -p <projeto> [--env-file <arquivo>] [--] [valor...]

  -p <projeto>   projeto do compose (obrigatório, sem padrão)
  --env-file     arquivo de ambiente do compose (padrão: o .env da raiz do repositório)
  valor          texto a procurar (4 caracteres ou mais). Também pela variável LOG_CHECK_VALUES,
                 um por linha, que não fica no histórico do shell como um argumento

Saída: 0 nada encontrado; 1 algum valor encontrado; 2 uso errado ou log que não pôde ser lido ou veio vazio.
USAGE
	exit 2
}

# The form the value takes in a URL, as the proxy would write it in its own error messages
urlencode() {
	local LC_ALL=C text=$1 out='' char i
	for ((i = 0; i < ${#text}; i++)); do
		char=${text:i:1}
		case $char in
			[a-zA-Z0-9._~-]) out+=$char ;;
			*)
				printf -v char '%%%02X' $(($(printf '%d' "'$char") & 255))
				out+=$char
				;;
		esac
	done
	printf '%s' "$out"
}

project=''
env_file=()
values=()
while (($# > 0)); do
	case $1 in
		-p)
			(($# > 1)) || usage
			project=$2
			shift 2
			;;
		--env-file)
			(($# > 1)) || usage
			env_file=(--env-file "$2")
			shift 2
			;;
		--)
			shift
			values+=("$@")
			break
			;;
		-*) usage ;;
		*)
			values+=("$1")
			shift
			;;
	esac
done

while IFS= read -r line; do
	if [[ -n $line ]]; then
		values+=("$line")
	fi
done <<<"${LOG_CHECK_VALUES:-}"

[[ -n $project ]] || usage
((${#values[@]} > 0)) || usage
for value in "${values[@]}"; do
	if ((${#value} < 4)); then
		echo "Valor curto demais (menos de 4 caracteres): daria alarme falso." >&2
		exit 2
	fi
done

root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
compose=(docker compose --project-directory "$root" -f "$root/compose.yaml" -p "$project" "${env_file[@]}")

found=0
for service in proxy db app; do
	# Kept in memory: the logs may hold exactly what should not be written anywhere else
	logs=$("${compose[@]}" logs --no-color --no-log-prefix "$service") || {
		echo "Não foi possível ler o log de $service." >&2
		exit 2
	}
	if [[ -z $logs ]]; then
		echo "O log de $service veio vazio (o projeto '$project' está no ar?)." >&2
		exit 2
	fi

	number=0
	for value in "${values[@]}"; do
		number=$((number + 1))
		encoded=$(urlencode "$value")
		# Also with "+" for the spaces, as a form would send them
		if lines=$(printf '%s\n' "$logs" |
			grep -F -i -c -e "$value" -e "$encoded" -e "${encoded//%20/+}"); then
			echo "ENCONTRADO: valor $number no log de $service ($lines linha(s))."
			found=1
		elif [[ $lines != 0 ]]; then
			echo "A busca no log de $service falhou." >&2
			exit 2
		fi
	done
done

if ((found == 0)); then
	echo "Nada encontrado: ${#values[@]} valor(es) em proxy, db e app."
fi
exit "$found"
